"""Compile pinned, attributable *data* into an isolated experimental pack.

No model/tagger/remote runtime. Input acquisition is explicit build-time only.
Curated directional choices are not independently reviewed. Shared WordNet
synsets are lexical evidence, not proof of correct contextual sense choice.
"""
import argparse,collections,hashlib,json,shutil,unicodedata,urllib.request,zipfile
from pathlib import Path
from xml.etree import ElementTree
HERE=Path(__file__).resolve().parents[1]/"resources/iberian"
def norm(s):return unicodedata.normalize("NFC",s)
def rows(p,n):
 for i,line in enumerate(p.read_text(encoding="utf-8").splitlines(),1):
  if not line or line.startswith("#"):continue
  a=line.split("\t")
  if len(a)!=n or any(not x for x in a):raise ValueError(f"{p}:{i}: bad row")
  yield a
def digest(b):return hashlib.sha256(b).hexdigest()
def verify_blob(b,sha):
 assert hashlib.sha1(f"blob {len(b)}\0".encode()+b).hexdigest()==sha,"source blob mismatch"
def acquire(cache,allow_download):
 cache.mkdir(parents=True,exist_ok=True)
 sources=json.loads((HERE/"sources.json").read_text());audit=[]
 for s in sources:
  p=cache/s["id"];url=f'https://raw.githubusercontent.com/{s["repository"]}/{s["revision"]}/{s["path"]}'
  if not p.exists():
   if not allow_download:raise FileNotFoundError(p)
   with urllib.request.urlopen(url,timeout=120) as r: data=r.read(100_000_001)
   if len(data)>100_000_000:raise ValueError("source too large")
   verify_blob(data,s["git_blob_sha1"]);p.write_bytes(data)
  b=p.read_bytes();verify_blob(b,s["git_blob_sha1"])
  audit.append({**s,"url":url,"sha256":digest(b),"bytes":len(b)})
 return audit
def cardinal_words(lang,value,gender):
 """Canonical attributive cardinal morphology; exact integers 2–99."""
 assert 2<=value<=99 and gender in ("m","f")
 if lang=="es":
  small="cero un dos tres cuatro cinco seis siete ocho nueve diez once doce trece catorce quince dieciséis diecisiete dieciocho diecinueve".split()
  tens="cero diez veinte treinta cuarenta cincuenta sesenta setenta ochenta noventa".split()
  d,u=divmod(value,10)
  if value<20:return small[value]
  if value==21:return "veintiuna" if gender=="f" else "veintiún"
  if 22<=value<=29:return ("veintidós","veintitrés","veinticuatro","veinticinco","veintiséis","veintisiete","veintiocho","veintinueve")[value-22]
  return tens[d]+(" y "+("una" if u==1 and gender=="f" else small[u]) if u else "")
 small="zero um dois três quatro cinco seis sete oito nove dez onze doze treze quatorze quinze".split()
 small+=["dez"+x for x in ("esseis","essete","oito","enove")]
 if gender=="f":small[1:3]=["uma","duas"]
 if value<20:return small[value]
 tens="zero dez vinte trinta quarenta cinquenta sessenta setenta oitenta noventa".split()
 d,u=divmod(value,10)
 return tens[d]+(" e "+small[u] if u else "")

def panlex_edges(path):
 """Extract only the explicit es→pt TIAD member; do not read weights,
 pivot through other languages, or treat these untyped edges as senses."""
 import io
 result=collections.defaultdict(set)
 with zipfile.ZipFile(path) as archive:
  names=[n for n in archive.namelist() if n.rsplit("/",1)[-1]=="es-pt.tsv"]
  if len(names)!=1:raise ValueError("expected one PanLex es-pt.tsv member")
  member=archive.getinfo(names[0])
  if member.file_size>150_000_000:raise ValueError("PanLex bilingual member limit")
  def literal(field,lang):
   suffix="@"+lang
   if not field.endswith(suffix):return None
   value=field[:-len(suffix)]
   try:value=json.loads(value) if value.startswith('"') else value
   except ValueError:return None
   value=norm(value).casefold()
   return value if value.isalpha() else None
  with archive.open(member) as raw,io.TextIOWrapper(raw,encoding="utf-8") as stream:
   for line in stream:
    row=line.rstrip("\r\n").split("\t")
    if len(row)<8:continue
    es,pt=literal(row[0],"es"),literal(row[7],"pt")
    if not es or not pt:continue
    # Retain the two source lexical-entry URIs for traceability.
    if not row[1] or not row[5]:continue
    result[es,pt].add((row[1],row[5]))
 if not result:raise ValueError("PanLex extraction yielded no lexical edges")
 return result

def apertium_linkage_witnesses(path):
 """Extract only literal fixed, bidirectional conjunction relations.
 No stem transducer or sense ranking. The runtime separately checks mood."""
 def literal(node):
  if node is None:return None
  pieces=[node.text or ""];tags=[]
  for child in node:
   if child.tag=="b":
    if tags or child.text or child.attrib:return None
    pieces.extend((" ",child.tail or ""))
   elif child.tag=="s":
    tags.append(child.get("n"))
    if (child.tail or "").strip():return None
   else:return None
  return norm("".join(pieces)).casefold() if tags==["cnjadv"] else None
 wanted={("ya que","já que"),("dado que","dado que"),("aunque","ainda que")}
 witnesses=collections.defaultdict(list)
 root=ElementTree.parse(path).getroot()
 for section in root.findall("section"):
  if section.get("id")!="main" or section.get("type")!="standard":continue
  for n,e in enumerate(section.findall("e"),1):
   if e.get("v") not in (None,"br") or e.get("r") is not None or len(e)!=1:continue
   if e[0].tag=="i":left=right=literal(e[0])
   elif e[0].tag=="p" and [x.tag for x in e[0]]==["l","r"]:left,right=map(literal,e[0])
   else:continue
   if (left,right) in wanted:witnesses[left,right].append(n)
 assert set(witnesses)==wanted,("missing fixed conjunction source witness",sorted(wanted-set(witnesses)))
 return witnesses

def apertium_relations(path):
 """Extract explicitly directional Brazilian lexical witnesses.
 Reject paradigms, nonstandard variants, grammatical transformations and
 multiword entries as admissible pairs. Retain competing target readings
 as veto evidence; do not execute any Apertium program or rank by frequency.
 """
 root=ElementTree.parse(path).getroot()
 result=collections.defaultdict(lambda:collections.defaultdict(set))
 pos_tags={"n":"n","adj":"a","vblex":"v"}
 def side(node):
  if node is None:return None
  tags=[x.attrib.get("n") for x in node if x.tag=="s"]
  if not tags or tags[0] not in pos_tags:return None
  # An entry with inflection, clitic or other lexical structure is not
  # an unrestricted lemma relation. Gender annotations are harmless.
  if any(t not in {"m","f","mf","GD","ND"} for t in tags[1:]):return None
  if any(x.tag!="s" or (x.tail or "").strip() for x in node):return None
  word=norm(node.text or "").casefold()
  if not word.isalpha():return None
  return word,pos_tags[tags[0]]
 for section in root.findall("section"):
  if section.get("id")!="main" or section.get("type")!="standard":continue
  for index,e in enumerate(section.findall("e"),1):
   if e.get("v") not in (None,"br") or e.get("r") not in (None,"LR","RL") or set(e.attrib)-{"v","r","a"}:continue
   kids=list(e)
   if len(kids)!=1:continue
   if kids[0].tag=="i":left=right=side(kids[0])
   elif kids[0].tag=="p" and [x.tag for x in kids[0]]==["l","r"]:left,right=map(side,kids[0])
   else:continue
   # Non-simple targets cannot be used or silently discarded to claim
   # a unique mapping. A sentinel keeps this ambiguity visible.
   if left and e.get("r")!="RL":
    result["es",*left][right[0] if right and right[1]==left[1] else "!unsupported"].add(index)
   if right and e.get("r")!="LR":
    result["pt-BR",*right][left[0] if left and left[1]==right[1] else "!unsupported"].add(index)
 return result

def apertium_morphological_cells(root,lang):
 """Expand only literal one-level finite-state dictionary paths.

 No runtime, regex, clitic joins, generated suffix guesses or probabilistic
 tagger. Require an identical analysis and generation path. Preserve
 conflicting attested forms as a reason to withhold the cell.
 """
 def directions(e):
  if e.get("v") not in ((None,"br") if lang=="pt-BR" else (None,)):return set()
  return {None:{"LR","RL"},"LR":{"LR"},"RL":{"RL"}}.get(e.get("r"),set())
 def side(n):
  if n is None:return None
  text=norm(n.text or "").casefold()
  if text and not text.isalpha():return None
  tags=[]
  for x in n:
   if x.tag!="s" or set(x.attrib)!={"n"} or (x.tail or "").strip():return None
   tags.append(x.get("n"))
  return text,tuple(tags)
 def part(node):
  if node.tag=="i":
   a=side(node);return (a,a) if a else None
  if node.tag=="p" and [x.tag for x in node]==["l","r"]:
   l,r=map(side,node)
   return (l,r) if l and r else None
  return None
 def feature(tags):
  if len(tags)==3 and tags[0] in {"n","adj"} and tags[1] in {"m","f","mf"} and tags[2] in {"sg","pl","sp"}:
   genders=("m","f") if tags[1]=="mf" else (tags[1],)
   numbers=("sg","pl") if tags[2]=="sp" else (tags[2],)
   return [("nominal",("noun" if tags[0]=="n" else "adj",g,n)) for g in genders for n in numbers]
  if len(tags)==4 and tags[0]=="vblex" and tags[2] in {"p1","p2","p3"} and tags[3] in {"sg","pl"}:
   p=tags[2][1];n=tags[3]
   if tags[1]=="imp":return [("imperative",())]
   tense={"pri":"present","pii":"imperfect","ifi":"past","fti":"future","cni":"conditional","prs":"subj_present","fts":"subj_future"}.get(tags[1])
   if not tense or (tense=="subj_future" and lang!="pt-BR") or p=="2":return []
   return [("finite",(p,n,tense))]
  return []
 pars={}
 for par in root.findall("./pardefs/pardef"):
  entries=[]
  for rowno,e in enumerate(par.findall("e"),1):
   d=directions(e)
   if not d or len(e)!=1:continue
   a=part(e[0])
   if not a or a[0][1]:continue
   if feature(a[1][1]):entries.append((a,d,rowno))
  pars[par.get("n")]=entries
 paths=collections.defaultdict(lambda:collections.defaultdict(lambda:collections.defaultdict(set)))
 imperatives=set()
 def accept(lemma,surface,tags,d,witness):
  if not d or not surface or not surface.isalpha():return
  for kind,cell in feature(tags):
   if kind=="imperative":imperatives.add(surface);continue
   if lang=="pt-BR" and kind=="finite" and cell==("1","pl","past") and surface.endswith("ámos"):continue
   for direction in d:paths[kind,(lemma,*cell)][surface][direction].add(witness)
 for section in root.findall("section"):
  if section.get("id")!="main" or section.get("type")!="standard":continue
  for index,e in enumerate(section.findall("e"),1):
   lemma=norm(e.get("lm","")).casefold();d=directions(e)
   if not lemma.isalpha() or not d:continue
   if len(e)==1:
    a=part(e[0])
    if a and a[1][0]==lemma:accept(lemma,a[0][0],a[1][1],d,(index,"literal",0))
   elif len(e)==2 and e[1].tag=="par":
    a=part(e[0]);name=e[1].get("n")
    if not a or a[0][1] or a[1][1] or name not in pars:continue
    for suffix,sd,rowno in pars[name]:
     if a[1][0]+suffix[1][0]!=lemma:continue
     accept(lemma,a[0][0]+suffix[0][0],suffix[1][1],d&sd,(index,name,rowno))
 result={"nominal":{},"finite":{}}
 for (kind,key),surfaces in sorted(paths.items()):
  if len(surfaces)!=1:continue
  surface,dirs=next(iter(surfaces.items()))
  if set(dirs)!={"LR","RL"}:continue
  result[kind][key]=(surface,sorted(dirs["LR"]|dirs["RL"]))
 return result,imperatives

def independently_supported_cells(observed,keys,apertium,apertium_key):
 """An absent annotation is not a conflict; differing positive
 annotations are. Require two independent agreeing sources."""
 result={}
 for cell in sorted(observed[0].keys()|observed[1].keys()):
  left,right=(o.get(cell,set()) for o in observed)
  if left and right and left!=right:continue
  values=left or right
  if len(values)!=1:continue
  surface=next(iter(values));witnesses=tuple(k for k,o in zip(keys,observed) if o.get(cell)==values)
  if len(witnesses)==2:result[cell]=(surface,witnesses)
  elif cell in apertium and apertium[cell][0]==surface:result[cell]=(surface,(*witnesses,apertium_key))
 return result

def wn(path,lang):
 data=collections.defaultdict(set)
 for line in path.open(encoding="utf-8"):
  if line.startswith("#"):continue
  row=line.rstrip("\n").split("\t")
  if len(row)!=3 or row[1] not in (lang+":lemma","lemma"):continue
  syn=row[0];pos=syn[-1]
  if pos=="s":pos="a"
  data[(norm(row[2].replace("_"," ")).casefold(),pos)].add(syn)
 return data
def ownpt_supplement(lines):
 """Extract literal labels from pinned OWN-PT WordSense subjects.
 Retain Princeton WordNet 3.0 offset and satellite distinction.
 No gloss matching, spelling similarity or generated senses."""
 import re
 out=collections.defaultdict(set);identity=None
 head=re.compile(r"^own-pt:wordsense-([0-9]{8}-[nvars])-[0-9]+ a owns:WordSense ;$")
 label=re.compile(r'^    rdfs:label ("(?:[^"\\]|\\.)*")@pt ;$')
 for line in lines:
  line=line.rstrip("\r\n")
  if not line or not line.startswith(" "):
   m=head.fullmatch(line);identity=m.group(1) if m else None
  if not identity:continue
  m=label.fullmatch(line)
  if not m:continue
  try:word=norm(json.loads(m.group(1))).casefold()
  except ValueError:continue
  if word.isalpha():out[word,"a" if identity.endswith("-s") else identity[-1]].add(identity)
 return out

def wordnet_intransitive_frames(path):
 """Read only the published verb frames and licence from the pinned ZIP.

 WordNet frames describe English senses. They are a necessary filter,
 NOT a certified Spanish or Brazilian valency dictionary. Only
 generic frames 1 (Something verbs) and 2 (Somebody verbs) are admitted.
 Any transitive, PP, infinitival or lexical-specific frame disqualifies
 the sense. No executable archive member is loaded or extracted.
 """
 selected={}
 with zipfile.ZipFile(path) as z:
  data=z.read("wordnet/data.verb").decode("ascii")
  notice=z.read("wordnet/LICENSE")
  for line in data.splitlines():
   if not line or not line[0].isdigit():continue
   a=line.split("|",1)[0].split()
   assert a[2]=="v"
   n=int(a[3],16);i=4+2*n
   pointers=int(a[i]);i+=1+4*pointers
   count=int(a[i]);i+=1
   assert len(a)==i+3*count
   frames=[]
   for j in range(count):
    marker,num,word=a[i+3*j:i+3*j+3]
    assert marker=="+"
    frames.append((int(num),int(word,16)))
   if frames and all(num in (1,2) and word==0 for num,word in frames):
    # Require an animate generic subject frame for this first pilot.
    # Purely impersonal or nonhuman predicates are left for future work.
    if any(num==2 for num,word in frames):selected[a[0]+"-v"]=sorted({num for num,word in frames})
 return selected,notice
def wordnet_generic_subject_frames(path,frame=2):
 # Positive English sense-level intransitive evidence, even if the
 # same sense also licenses an object. It is not proof of Iberian valency:
 # both languages must independently attest a complete intransitive use.
 selected=set()
 with zipfile.ZipFile(path) as z:
  for line in z.read("wordnet/data.verb").decode("ascii").splitlines():
   if not line or not line[0].isdigit():continue
   a=line.split("|",1)[0].split()
   i=4+2*int(a[3],16);i+=1+4*int(a[i]);count=int(a[i]);i+=1
   frames=[(int(a[i+3*j+1]),int(a[i+3*j+2],16)) for j in range(count)]
   if (frame,0) in frames:selected.add(a[0]+"-v")
 return selected

def wordnet_simple_role_partitions(path):
 """Explicit generic frames for simple finite clauses, not inferred valency.
 A missing or word-specific frame cannot exclude a competing sense."""
 result={}
 with zipfile.ZipFile(path) as z:
  for line in z.read("wordnet/data.verb").decode("ascii").splitlines():
   if not line or not line[0].isdigit():continue
   a=line.split("|",1)[0].split();i=4+2*int(a[3],16);i+=1+4*int(a[i]);count=int(a[i]);i+=1
   frames=[(int(a[i+3*j+1]),int(a[i+3*j+2],16)) for j in range(count)]
   if frames and all(n in {1,2,8,9,10,11} and w==0 for n,w in frames):
    result[a[0]+"-v"]=frozenset(n for n,w in frames)
 return result

def simple_role_partition(senses,frames,pos):
 if not senses or not senses<=frames.keys():return None
 allowed={1,2} if pos=="vi" else {8,11}
 return {s:frames[s]&allowed for s in sorted(senses) if frames[s]&allowed}

def wordnet_physical_transitive_frames(path):
 # English generic WordNet frame 8: Somebody verbs something.
 # Lexicographer file 34 consumption, 35 contact, 36 creation,
 # 40 possession. Reject any competing complement frame, word-specific
 # annotation, or nonphysical verb class. This is NOT Iberian valency gold.
 # https://wordnet.princeton.edu/documentation/wninput5wn
 result={}
 with zipfile.ZipFile(path) as z:
  data=z.read("wordnet/data.verb").decode("ascii")
 for line in data.splitlines():
  if not line or not line[0].isdigit():continue
  a=line.split("|",1)[0].split();lex=int(a[1])
  if lex not in (34,35,36,40):continue
  i=4+2*int(a[3],16);i+=1+4*int(a[i]);count=int(a[i]);i+=1
  frames=[(int(a[i+3*j+1]),int(a[i+3*j+2],16)) for j in range(count)]
  if frames and all(num==8 and word==0 for num,word in frames):
   result[a[0]+"-v"]=(lex,("food",) if lex==34 else ("artifact","object"))
 return result
def wordnet_immediate_hypernyms(path):
 """Pinned WordNet noun taxonomy: literal synset-level @ links only."""
 parents=collections.defaultdict(set);children=collections.defaultdict(set)
 with zipfile.ZipFile(path) as z:
  for line in z.read("wordnet/data.noun").decode("ascii").splitlines():
   if not line or not line[0].isdigit():continue
   a=line.split("|",1)[0].split();i=4+2*int(a[3],16);count=int(a[i]);i+=1
   for j in range(count):
    symbol,offset,pos,scope=a[i+4*j:i+4*j+4]
    if symbol=="@" and pos=="n" and scope=="0000":
     child,parent=a[0]+"-n",offset+"-n"
     parents[child].add(parent);children[parent].add(child)
 return parents,children

def witnessed_argument_slots(source,target,noun_edges,parents,children):
 """Join explicit grammatical role evidence, not whole sentences.

 Each role witness has a complete noun inventory. Exact matching is
 preferred. A narrow taxonomy family is productive only with two
 distinct monosemous descendants independently witnessed on BOTH sides.
 Require the candidate noun itself (or its exact sense set) to be
 observed on at least one side. Never generalize from a broad domain,
 partial sense overlap, frequency, or a single ambiguous witness.
 """
 def families(witnesses):
  result=collections.defaultdict(set)
  for senses in witnesses:
   if len(senses)!=1:continue
   syn=next(iter(senses))
   for parent in parents.get(syn,set()):
    # Restrict to specific immediate families; generic taxonomic
    # nodes with many children are not semantic selection evidence.
    if 2<=len(children.get(parent,set()))<=32:result[parent].add(syn)
  return {k:v for k,v in result.items() if len(v)>=2}
 left,right=families(source),families(target)
 result=[]
 for ss,ns,nt in noun_edges:
  if not ss or ss not in source and ss not in target:continue
  if ss in source and ss in target:
   result.append({"source_id":ns,"target_id":nt,"shared_synsets":sorted(ss),
      "source_witnesses":source[ss],"target_witnesses":target[ss],"license":"exact_bilingual_role"})
   continue
  if len(ss)!=1:continue
  syn=next(iter(ss));shared=sorted(parents.get(syn,set())&left.keys()&right.keys())
  if not shared:continue
  result.append({"source_id":ns,"target_id":nt,"shared_synsets":[syn],
     "license":"productive_immediate_hypernym_role",
     "families":[{"hypernym":p,
       "source":[{"synset":s,"witnesses":source[frozenset({s})]} for s in sorted(left[p])],
       "target":[{"synset":s,"witnesses":target[frozenset({s})]} for s in sorted(right[p])]} for p in shared],
     "source_witnesses":source.get(ss,[]),"target_witnesses":target.get(ss,[])})
 return result

def wordnet_noun_classes(path):
 # Princeton WordNet 3.0 lexicographer file numbers (noun.*).
 # Broad semantic classes constrain, rather than invent, a lexical mapping.
 names={4:"act",5:"animal",6:"artifact",7:"attribute",8:"body",9:"cognition",10:"communication",11:"event",12:"feeling",13:"food",15:"location",16:"motive",17:"object",18:"person",19:"phenomenon",20:"plant",22:"process",23:"quantity",24:"relation",25:"shape",26:"state",27:"substance",28:"time"}
 with zipfile.ZipFile(path) as z:
  data=z.read("wordnet/data.noun").decode("ascii")
 result={}
 for line in data.splitlines():
  if not line or not line[0].isdigit():continue
  offset,lexfile,pos,*_=line.split("|",1)[0].split()
  assert pos=="n"
  if int(lexfile) in names:result[offset+"-n"]=names[int(lexfile)]
 return result

def ud_object_annotations(lines):
 # Only positive basic dependency evidence. No frequency, learned
 # parameters, inferred translations, or original sentences retained.
 # Reject competing complements and reflexive/passive constructions.
 result=collections.defaultdict(set);sentence={}
 def collect(nodes):
  children=collections.defaultdict(list)
  for row in nodes.values():
   if row[6].isdigit():children[int(row[6])].append(row)
  for i,v in nodes.items():
   if v[3]!="VERB" or "Voice=Pass" in v[5]:continue
   deps=children[i]
   if any(d[7].split(":")[0] in {"expl","iobj","ccomp","xcomp"} or d[7] in {"nsubj:pass","obl:arg","obl:agent","aux:pass"} for d in deps):continue
   subjects=[d for d in deps if d[7]=="nsubj" and d[3] in {"NOUN","PRON","PROPN"}]
   objects=[d for d in deps if d[7]=="obj" and d[3]=="NOUN"]
   if len(subjects)!=1 or len(objects)!=1:continue
   obj=objects[0]
   if any(d[7] in {"case","conj","acl","acl:relcl"} for d in children[int(obj[0])]):continue
   verb,noun=(norm(x).casefold() for x in (v[2],obj[2]))
   if verb.isalpha() and noun.isalpha():result[verb].add(noun)
 for line in lines:
  line=line.rstrip("\n\r")
  if not line:
   collect(sentence);sentence={};continue
  if line.startswith("#"):continue
  row=line.split("\t")
  if len(row)==10 and row[0].isdigit():sentence[int(row[0])]=row
 collect(sentence)
 return result

def ud_intransitive_annotations(lines):
 # Positive, complete finite use with an overt nominal/pronominal
 # subject. An omitted object of a known transitive sense is NOT by
 # itself proof of intransitivity; the WordNet frame gate is separate.
 result=set();sentence={}
 def collect(nodes):
  children=collections.defaultdict(list)
  for row in nodes.values():
   if row[6].isdigit():children[int(row[6])].append(row)
  for i,v in nodes.items():
   if v[3]!="VERB" or "VerbForm=Fin" not in v[5] or "Voice=Pass" in v[5]:continue
   deps=children[i]
   if len([d for d in deps if d[7]=="nsubj" and d[3] in {"NOUN","PRON","PROPN"}])!=1:continue
   if any(d[7].split(":")[0] in {"obj","iobj","expl","obl","ccomp","xcomp","aux","cop","nmod","advcl","conj"} or d[7].startswith("nsubj:") for d in deps):continue
   lemma=norm(v[2]).casefold()
   if lemma.isalpha():result.add(lemma)
 for line in lines:
  line=line.rstrip("\n\r")
  if not line:
   collect(sentence);sentence={};continue
  if line.startswith("#"):continue
  row=line.split("\t")
  if len(row)==10 and row[0].isdigit():sentence[int(row[0])]=row
 collect(sentence)
 return result

def ud_postverbal_adverb_annotations(lines):
 """Literal finite predicate + postverbal -mente adverb dependencies."""
 result=collections.defaultdict(set);nodes={}
 def collect():
  for i,row in nodes.items():
   if row[3]!="ADV" or row[7]!="advmod" or not row[6].isdigit():continue
   head=nodes.get(int(row[6]))
   if not head or head[3]!="VERB" or "VerbForm=Fin" not in head[5] or int(row[6])>=i:continue
   surface,lemma=(norm(x).casefold() for x in row[1:3])
   verb=norm(head[2]).casefold()
   if surface!=lemma or not lemma.isalpha() or not lemma.endswith("mente") or not verb.isalpha():continue
   result[verb].add(lemma)
 for line in lines:
  if not line.strip():
   collect();nodes={};continue
  if line.startswith("#"):continue
  row=line.rstrip("\r\n").split("\t")
  if len(row)==10 and row[0].isdigit():nodes[int(row[0])]=row
 collect()
 return result

def ud_finite_feature_cells(lines,lang):
 """Literal finite VERB feature cells in independent annotated training data.

 Never use a corpus token as an inferred paradigm, an auxiliary compound
 or a clitic-bearing verb. Preserve contradictions until selection.
 """
 result=collections.defaultdict(set);imperatives=set()
 for line in lines:
  if not line.strip() or line.startswith("#"):continue
  row=line.rstrip("\r\n").split("\t")
  if len(row)!=10 or not row[0].isdigit() or row[3]!="VERB":continue
  surface,lemma=(norm(x).casefold() for x in row[1:3])
  if not surface.isalpha() or not lemma.isalpha():continue
  fs=dict(x.split("=",1) for x in row[5].split("|") if "=" in x)
  if fs.get("Mood")=="Imp":imperatives.add(surface)
  if fs.get("VerbForm")!="Fin" or fs.get("Voice") not in {None,"Act"} or fs.get("Gender"):continue
  p=fs.get("Person");n={"Sing":"sg","Plur":"pl"}.get(fs.get("Number"))
  if p not in {"1","2","3"} or not n or (p=="2" and (n=="pl" or lang=="pt-BR")):continue
  mood=fs.get("Mood");tense=fs.get("Tense");aspect=fs.get("Aspect")
  if mood=="Ind" and tense in {"Pres","Past","Imp","Fut"}:
   if tense=="Past" and aspect not in {None,"Perf"}:continue
   t={"Pres":"present","Past":"past","Imp":"imperfect","Fut":"future"}[tense]
  elif mood=="Cnd" and tense in {None,"Pres"}:t="conditional"
  elif mood=="Sub" and tense=="Pres":t="subj_present"
  elif lang=="pt-BR" and mood=="Sub" and tense=="Fut":t="subj_future"
  else:continue
  if surface.endswith("ámos") and lang=="pt-BR" and (p,n,t)==("1","pl","past"):continue
  result[lemma,p,n,t].add(surface)
 return result,imperatives

def ud_nominal_feature_cells(lines):
 """Collect literal NOUN/ADJ feature cells, not inferred paradigms."""
 result=collections.defaultdict(set)
 for line in lines:
  if not line.strip() or line.startswith("#"):continue
  row=line.rstrip("\r\n").split("\t")
  if len(row)!=10 or not row[0].isdigit() or row[3] not in {"NOUN","ADJ"}:continue
  surface,lemma=(norm(x).casefold() for x in row[1:3])
  if not surface.isalpha() or not lemma.isalpha():continue
  features=dict(x.split("=",1) for x in row[5].split("|") if "=" in x)
  gender={"Masc":"m","Fem":"f"}.get(features.get("Gender"))
  number={"Sing":"sg","Plur":"pl"}.get(features.get("Number"))
  if not gender or not number:continue
  if features.get("Degree") not in {None,"Pos"} or features.get("VerbForm"):continue
  result[lemma,"noun" if row[3]=="NOUN" else "adj",gender,number].add(surface)
 return result

def ud_nominal_subject_annotations(lines):
 """Positive finite subject/valency witnesses, with no sentence text retained."""
 result=collections.defaultdict(set);nodes={}
 def collect(nodes):
  children=collections.defaultdict(list)
  for row in nodes.values():
   if row[6].isdigit():children[int(row[6])].append(row)
  for i,v in nodes.items():
   if v[3]!="VERB" or "VerbForm=Fin" not in v[5] or "Voice=Pass" in v[5]:continue
   deps=children[i]
   if any(d[7].split(":")[0] in {"expl","iobj","ccomp","xcomp","aux","cop","obl","advcl","conj"} or d[7].startswith("nsubj:") for d in deps):continue
   subjects=[d for d in deps if d[7]=="nsubj"]
   objects=[d for d in deps if d[7]=="obj"]
   if len(subjects)!=1 or subjects[0][3]!="NOUN" or len(objects)>1:continue
   if objects and objects[0][3]!="NOUN":continue
   if any(d[7].split(":")[0] in {"case","conj","acl"} for d in children[int(subjects[0][0])]):continue
   verb,noun=(norm(x).casefold() for x in (v[2],subjects[0][2]))
   if verb.isalpha() and noun.isalpha():result[verb,"vt" if objects else "vi"].add(noun)
 for line in lines:
  if not line.strip():
   collect(nodes);nodes={};continue
  if line.startswith("#"):continue
  row=line.rstrip("\r\n").split("\t")
  if len(row)==10 and row[0].isdigit():nodes[int(row[0])]=row
 collect(nodes)
 return result

def ud_joint_core_frames(lines,lang):
 """Complete observed active finite subject/predicate/object frames.
 A joint frame does not project separately observed roles into an
 unwitnessed Cartesian product. No raw sentence is retained."""
 pronouns={"es":{"yo":"i","nosotros":"we","él":"he","ella":"she","ellos":"they_m","ellas":"they_f"},
  "pt-BR":{"eu":"i","nós":"we","ele":"he","ela":"she","eles":"they_m","elas":"they_f"}}[lang]
 result=set();nodes={}
 def collect():
  children=collections.defaultdict(list)
  for row in nodes.values():
   if row[6].isdigit():children[int(row[6])].append(row)
  for i,v in nodes.items():
   if v[3]!="VERB":continue
   fs=dict(x.split("=",1) for x in v[5].split("|") if "=" in x)
   if fs.get("VerbForm")!="Fin" or fs.get("Voice") not in {None,"Act"} or fs.get("Mood")!="Ind":continue
   deps=children[i]
   if any(d[7].split(":")[0] in {"expl","iobj","ccomp","xcomp","aux","cop","obl","advcl","conj"} or d[7].startswith("nsubj:") for d in deps):continue
   subjects=[d for d in deps if d[7]=="nsubj"];objects=[d for d in deps if d[7]=="obj"]
   if len(subjects)!=1 or len(objects)>1:continue
   sub=subjects[0]
   if sub[3]=="PRON":
    kind="pron";subject=pronouns.get(norm(sub[1]).casefold())
    if not subject:continue
   elif sub[3]=="NOUN":
    kind="noun";subject=norm(sub[2]).casefold()
    if not subject.isalpha():continue
   else:continue
   if any(d[7].split(":")[0] in {"case","conj","appos","acl"} for d in children[int(sub[0])]):continue
   obj="-"
   if objects:
    o=objects[0]
    if o[3]!="NOUN" or any(d[7].split(":")[0] in {"case","conj","acl","appos"} for d in children[int(o[0])]):continue
    obj=norm(o[2]).casefold()
    if not obj.isalpha():continue
   verb=norm(v[2]).casefold()
   if verb.isalpha():result.add((verb,kind,subject,obj))
 for line in lines:
  if not line.strip():collect();nodes={};continue
  if line.startswith("#"):continue
  row=line.rstrip("\r\n").split("\t")
  if len(row)==10 and row[0].isdigit():nodes[int(row[0])]=row
 collect();return result

def ud_explicit_first_person_frames(lines,lang):
 """Independent overt first-person finite core clauses.

 A first-person pronoun denotes a speaker, not a guessed animate
 nominal. Retain only ordinary active finite predicates, with no
 extra argument, reflexive, passive, control or inferred subject.
 """
 result=collections.defaultdict(set);nodes={}
 pronouns={"es":{"yo":"i","nosotros":"we","nosotras":"we"},
           "pt-BR":{"eu":"i","nós":"we"}}[lang]
 def collect():
  children=collections.defaultdict(list)
  for row in nodes.values():
   if row[6].isdigit():children[int(row[6])].append(row)
  for i,v in nodes.items():
   if v[3]!="VERB":continue
   fs=dict(x.split("=",1) for x in v[5].split("|") if "=" in x)
   if fs.get("VerbForm")!="Fin" or fs.get("Person")!="1" or fs.get("Mood")!="Ind" or fs.get("Voice") not in {None,"Act"}:continue
   deps=children[i]
   if any(d[7].split(":")[0] in {"expl","iobj","ccomp","xcomp","aux","cop","obl","advcl","conj"} or d[7].startswith("nsubj:") for d in deps):continue
   subjects=[d for d in deps if d[7]=="nsubj"]
   objects=[d for d in deps if d[7]=="obj"]
   if len(subjects)!=1 or subjects[0][3]!="PRON" or len(objects)>1:continue
   subject=subjects[0];pron=pronouns.get(norm(subject[2]).casefold())
   if not pron or fs.get("Number")!=("Sing" if pron=="i" else "Plur"):continue
   if objects and objects[0][3]!="NOUN":continue
   lex=norm(v[2]).casefold()
   if lex.isalpha():result[lex,"vt" if objects else "vi"].add(pron)
 for line in lines:
  if not line.strip():collect();nodes={};continue
  if line.startswith("#"):continue
  row=line.rstrip("\r\n").split("\t")
  if len(row)==10 and row[0].isdigit():nodes[int(row[0])]=row
 collect();return result

def ud_prenominal_adjective_pairs(lines):
 """Positive contiguous prenominal amod dependencies with overt determiner.
 Keep only literal source lemma pairs, not original sentences."""
 pairs=set();nodes={}
 def collect():
  children=collections.defaultdict(list)
  for row in nodes.values():
   if row[6].isdigit():children[int(row[6])].append(row)
  for i,a in nodes.items():
   if a[3]!="ADJ" or a[7]!="amod" or not a[6].isdigit():continue
   j=int(a[6]);n=nodes.get(j)
   if not n or n[3]!="NOUN" or j!=i+1:continue
   if not any(d[7]=="det" and d[3]=="DET" and int(d[0])<i for d in children[j]):continue
   if any(d[7].split(":")[0] in {"conj","advmod","acl"} for d in children[i]):continue
   if "Degree=Cmp" in a[5] or "Degree=Sup" in a[5]:continue
   noun,adj=(norm(x).casefold() for x in (n[2],a[2]))
   if noun.isalpha() and adj.isalpha():pairs.add((noun,adj))
 for line in lines:
  if not line.strip():collect();nodes={};continue
  if line.startswith("#"):continue
  row=line.rstrip("\r\n").split("\t")
  if len(row)==10 and row[0].isdigit():nodes[int(row[0])]=row
 collect();return pairs

def ud_nominal_de_relations(lines):
 """Overt noun-to-noun nmod with literal de and matched definiteness."""
 observed=set();nodes={}
 def collect():
  children=collections.defaultdict(list)
  for row in nodes.values():
   if row[6].isdigit():children[int(row[6])].append(row)
  for i,row in nodes.items():
   if row[3]!="NOUN" or row[7]!="nmod" or not row[6].isdigit():continue
   head=nodes.get(int(row[6]))
   if not head or head[3]!="NOUN" or int(row[6])>=i:continue
   deps=children[i];cases=[d for d in deps if d[7]=="case"]
   if len(cases)!=1 or cases[0][2]!="de":continue
   if any(d[7].split(":")[0] in {"acl","appos","conj","cc","flat","fixed","nummod"} for d in deps):continue
   det=[d for d in deps if d[7]=="det"]
   if not det:mode="bare"
   elif len(det)==1 and det[0][3]=="DET" and "Definite=Def" in det[0][5].split("|"):mode="def"
   else:continue
   a,b=norm(head[2]).casefold(),norm(row[2]).casefold()
   if a.isalpha() and b.isalpha():observed.add((a,b,mode))
 for line in lines:
  if not line.strip():collect();nodes={};continue
  if line.startswith("#"):continue
  row=line.rstrip("\r\n").split("\t")
  if len(row)==10 and row[0].isdigit():nodes[int(row[0])]=row
 collect();return observed

def ud_predicative_adjectives(lines):
 """Collect explicit nominal-subject predication with ser or estar."""
 observed=collections.defaultdict(set)
 nodes={}
 def collect(nodes):
  children=collections.defaultdict(list)
  for row in nodes.values():
   if row[6].isdigit():children[int(row[6])].append(row)
  for i,head in nodes.items():
   if head[3]!="ADJ":continue
   dependents=children[i]
   copulas=[d for d in dependents if d[7]=="cop" and d[3]=="AUX"]
   subjects=[d for d in dependents if d[7]=="nsubj" and d[3] in {"NOUN","PRON","PROPN"}]
   if len(copulas)!=1 or len(subjects)>1:continue
   cop=copulas[0]
   # A real finite copula is a positive predication witness even with
   # postposed or omitted subject. Do not treat an infinitival,
   # passive, coordinated or governed adjective as a simple predicate.
   if "VerbForm=Fin" not in cop[5].split("|") or int(cop[0])>=i:continue
   if any(d[7].split(":")[0] in {"expl","xcomp","ccomp","obl","conj"} or d[7] in {"aux:pass","nsubj:pass"} for d in dependents):continue
   lemma=norm(head[2]).casefold()
   copula=copulas[0][2]
   if lemma.isalpha() and lemma not in {"tal","tanto","poco","pouco"} and copula in {"ser","estar"}:
    observed[lemma].add(copula)
 for line in lines:
  if not line.strip():
   collect(nodes);nodes={};continue
  if line.startswith("#"):continue
  row=line.rstrip("\r\n").split("\t")
  if len(row)==10 and row[0].isdigit():nodes[int(row[0])]=row
 collect(nodes)
 return observed

def ud_proper_person_spans(path,person_tags):
 """Extract complete, contiguous multi-token proper names from flat spans."""
 observed=set()
 def collect(nodes):
  deps=collections.defaultdict(list)
  for row in nodes.values():
   if row[6].isdigit():deps[int(row[6])].append(row)
  for i,root in nodes.items():
   if root[3]!='PROPN':continue
   if root[7].startswith("flat"):continue
   flat=[r for r in deps[i] if r[7] in {"flat","flat:name"}]
   if any(r[3]!="PROPN" for r in flat):continue
   parts=[root]+flat
   if not 2<=len(parts)<=4:continue
   parts.sort(key=lambda r:int(r[0]))
   if person_tags and not any(r[4]=='np0000p' for r in parts):continue
   ids=[int(r[0]) for r in parts]
   if ids!=list(range(ids[0],ids[0]+len(ids))):continue
   surfaces=[norm(r[1]) for r in parts]
   if all(x.isalpha() and x[0].isupper() for x in surfaces):observed.add(' '.join(surfaces))
 nodes={}
 for line in path.open(encoding='utf-8'):
  if not line.strip():collect(nodes);nodes={};continue
  if line.startswith('#'):continue
  r=line.rstrip('\r\n').split('\t')
  if len(r)==10 and r[0].isdigit():nodes[int(r[0])]=r
 collect(nodes)
 return observed

def ud_nominal_expressions(lines,lexemes):
 """Extract contiguous, closed nominal subtrees of 2–4 alphabetic tokens.
 Only an exact dictionary lemma is eligible; the corpus supplies literal
 feature cells, never an inferred inflection or translation."""
 result=collections.defaultdict(set)
 def collect(nodes):
  for start in sorted(nodes):
   for length in range(2,5):
    ids=set(range(start,start+length))
    if not ids<=nodes.keys():continue
    parts=[nodes[i] for i in sorted(ids)]
    if parts[0][3]!="NOUN" or any(r[3] not in {"NOUN","ADJ","ADP"} for r in parts):continue
    if not all(norm(r[1]).isalpha() and norm(r[2]).isalpha() for r in parts):continue
    lemma=" ".join(norm(r[2]).casefold() for r in parts)
    if lemma not in lexemes:continue
    root=parts[0]
    if not root[6].isdigit() or int(root[6]) in ids:continue
    if any(not r[6].isdigit() or int(r[6]) not in ids or r[7].split(":")[0] not in {"amod","nmod","compound","fixed","case","flat"} for r in parts[1:]):continue
    # ADP must mark an internal noun and never introduce an external
    # complement. No coordination or article/contraction guesses.
    if any(r[3]=="ADP" and (r[7]!="case" or nodes[int(r[6])][3]!="NOUN" or int(r[6])==start) for r in parts[1:]):continue
    # Reject disconnected cycles and separately modified internal words.
    connected=True
    for row in parts[1:]:
     seen=set();cur=int(row[0])
     while cur!=start:
      if cur in seen or cur not in ids or not nodes[cur][6].isdigit():connected=False;break
      seen.add(cur);cur=int(nodes[cur][6])
    if not connected:continue
    if any(i not in ids and r[6].isdigit() and int(r[6]) in ids-{start} for i,r in nodes.items()):continue
    fs=dict(x.split("=",1) for x in root[5].split("|") if "=" in x)
    g={"Masc":"m","Fem":"f"}.get(fs.get("Gender"))
    n={"Sing":"sg","Plur":"pl"}.get(fs.get("Number"))
    if not g or not n:continue
    surface=" ".join(norm(r[1]).casefold() for r in parts)
    result[lemma,g,n].add(surface)
 nodes={}
 for line in lines:
  if not line.strip():collect(nodes);nodes={};continue
  if line.startswith("#"):continue
  row=line.rstrip("\n\r").split("\t")
  if len(row)==10 and row[0].isdigit():nodes[int(row[0])]=row
 collect(nodes)
 return result

def unimorph(path,requested,lang,imperatives=None):
 result=collections.defaultdict(set);nom=collections.defaultdict(set);stats=collections.Counter()
 for line in path.open(encoding="utf-8"):
  row=line.rstrip("\r\n").split("\t")
  if len(row)!=3:stats["non_three_field_rows"]+=1;continue
  lemma,surface,tags=map(norm,row)
  lemma=lemma.casefold();surface=surface.casefold()
  fs=set(tags.split(";"));stats["rows"]+=1
  if not surface or any(not (c.isalpha() or unicodedata.category(c).startswith("M")) for c in surface):continue
  if imperatives is not None and {"V","IMP"}<=fs:imperatives.add(surface)
  # Keep real nominal morphology for the conservative synset-alignment
  # pass. Distinguish noun and adjective homographs.
  if ("N" in fs or "ADJ" in fs) and ("SG" in fs or "PL" in fs):
   # Gender-neutral adjective rows are explicitly attested for both
   # genders, not for nouns. Preserve the source's number features.
   if "ADJ" in fs and "N" not in fs and not fs&{"MASC","FEM"}:
    for n in ({"SG","PL"} & fs):
     for g in ("m","f"):nom[lemma,"adj",g,n.lower()].add(surface)
   if {"MASC","FEM"} & fs:
    for g in ({"MASC","FEM"} & fs):
     for n in ({"SG","PL"} & fs):
      nom[lemma,"noun" if "N" in fs else "adj","m" if g=="MASC" else "f",n.lower()].add(surface)
  if lemma not in requested:continue
  # Nonfinite gerund, not a finite present or a past participle.
  if lang=="es" and "V.CVB" in fs and "PRS" in fs and not fs&{"PST","FUT"}:
   # UniMorph's converb feature class also contains surface-attached
   # clitics (e.g. leyéndolo); these carry object information that this
   # bare-gerund grammar does not represent. All standard Spanish bare
   # gerunds end in -ndo, including irregular yendo and durmiendo.
   if not surface.endswith("ndo"):
    stats["attached_clitic_gerunds_withheld"]+=1
    continue
   result[lemma,"-","-","gerund"].add(surface);stats["attested_gerund_rows"]+=1
   continue
  if "V" not in fs or fs&{"IMP","NFIN","V.PTCP","V.CVB","PRF","FORM"}:continue
  person=fs&{"1","2","3"};number=fs&{"SG","PL"}
  if len(person)!=1 or len(number)!=1:continue
  if "COND" in fs and not fs&{"IND","SBJV"}:tense="conditional"
  elif {"SBJV","PRS"}<=fs and not fs&{"IND","PST","FUT"}:tense="subj_present"
  elif "IND" not in fs or fs&{"SBJV","COND"}:continue
  elif "PRS" in fs and not fs&{"PST","FUT"}:tense="present"
  elif "PST" in fs and "PFV" in fs and "IPFV" not in fs:tense="past"
  elif "PST" in fs and "IPFV" in fs and "PFV" not in fs:tense="imperfect"
  elif "FUT" in fs and "PST" not in fs:tense="future"
  else:continue
  # No European second-person plural generation. Spanish 2sg forms
  # are admitted only when the feature cell is unique. No choice by frequency.
  p=next(iter(person));n=next(iter(number)).lower()
  if p=="2" and n=="pl":continue
  if lang=="pt-BR" and p=="2":continue # standard Brazilian você/vocês use 3rd-person verbs
  if lang=="pt-BR" and p=="1" and n=="pl" and tense=="past" and surface.endswith("ámos"):
   surface=surface[:-4]+"amos";stats["pt_br_past_variant_normalized"]+=1
  result[lemma,p,n,tense].add(surface)
  stats["selected_verb_rows"]+=1
 return result,nom,stats
def portilex(path,pos):
 result=collections.defaultdict(set);stats=collections.Counter()
 for line in path.open(encoding="utf-8"):
  row=line.rstrip("\r\n").split("\t")
  if len(row)!=3:stats["malformed"]+=1;continue
  surface,lemma,features=row
  stats["rows"]+=1
  try:fs=dict(x.split("=",1) for x in features.split("|"))
  except ValueError:stats["unparsed_features"]+=1;continue
  # No participial derivation, abbreviations, proper-name guessing or
  # unannotated common gender in this nominal subset.
  if set(fs)!={"Gender","Number"}:continue
  g={"Masc":"m","Fem":"f"}.get(fs["Gender"]);n={"Sing":"sg","Plur":"pl"}.get(fs["Number"])
  if not g or not n:continue
  surface=norm(surface).casefold();lemma=norm(lemma).casefold()
  if not surface or not lemma or not all(c.isalpha() for c in surface+lemma):continue
  result[lemma,pos,g,n].add(surface);stats["selected_rows"]+=1
 return result,stats

def portilex_finite(paths,requested,imperatives=None):
 result=collections.defaultdict(set);stats=collections.Counter()
 for path in paths:
  for line in path.open(encoding="utf-8"):
   row=line.rstrip("\r\n").split("\t")
   if len(row)!=3:stats["malformed"]+=1;continue
   surface,lemma,features=row
   stats["rows"]+=1
   lemma=norm(lemma).casefold();surface=norm(surface).casefold()
   if imperatives is not None and surface.isalpha() and "Mood=Imp" in features.split("|"):imperatives.add(surface)
   if lemma not in requested:continue
   if not surface.isalpha():stats["nonlexical_surface"]+=1;continue
   try:fs=dict(x.split("=",1) for x in features.split("|"))
   except ValueError:stats["unparsed_features"]+=1;continue
   # UD finite indicative only. Past (simple perfect) and Imp (imperfect)
   # are explicitly distinct; no subjunctive, pluperfect or personal infinitive.
   if fs.get("VerbForm")=="Ger" and not ({"Person","Number","Gender","Mood"}&set(fs)):
    result[lemma,"-","-","gerund"].add(surface);stats["attested_gerund_rows"]+=1
    continue
   if fs.get("VerbForm")!="Fin":continue
   p=fs.get("Person");n={"Sing":"sg","Plur":"pl"}.get(fs.get("Number"))
   mood=fs.get("Mood")
   tense=fs.get("Tense")
   t="conditional" if mood=="Cnd" else {"Pres":"subj_present","Fut":"subj_future"}.get(tense) if mood=="Sub" else {"Pres":"present","Past":"past","Imp":"imperfect","Fut":"future"}.get(tense) if mood=="Ind" else None
   if p not in ("1","3") or not n or not t:continue
   result[lemma,p,n,t].add(surface);stats["selected_rows"]+=1
 return result,stats

def corroborated_target(targets,direct):
 # Preserve existing unique WordNet mappings. Only resolve previously
 # withheld multiple covers when independent direct evidence selects an
 # already eligible target; never widen the semantic or morphology gate.
 if len(targets)==1:return targets[0],False
 if len(targets)>1 and direct:
  supported={direct["target_lemma"]} if "target_lemma" in direct else set(direct.get("targets",{}))
  common=set(targets)&supported
  if len(common)==1:return next(iter(common)),True
 return None,False

def contextual_plan(groups,target_index):
 # Each documented source interpretation must survive. A partial plan
 # would falsely remove competing readings from the runtime lattice.
 plan={}
 if len(groups)<2:return None
 for semantic_class,senses in sorted(groups.items()):
  targets=target_index.get((semantic_class,frozenset(senses)),set())
  if len(targets)!=1:return None
  plan[semantic_class]=next(iter(targets))
 return plan if len(set(plan.values()))==len(plan) else None

def nominal_cell_compatibility(source,target,pos):
 # A missing cell is not a lexical contradiction. Only an independently
 # attested target feature cell can generate an output; other inputs
 # retain explicit runtime abstention. No invented plural or adjective.
 if pos=="noun":
  sg={g for (g,n),v in source.items() if v}
  tg={g for (g,n),v in target.items() if v}
  if len(sg)!=1 or len(tg)!=1:return set()
  return {n for (g,n),v in source.items() if v and len(target.get((next(iter(tg)),n),set()))==1}
 return {cell for cell,v in source.items() if v and len(target.get(cell,set()))==1}

def participial_cells(path,lang,lemmas):
 """Keep the attested agreement cells separate from finite morphology."""
 forms=collections.defaultdict(lambda:collections.defaultdict(set))
 if lang=="es":
  common={"V","V.PTCP","PST"};genders={"MASC":"m","FEM":"f"};numbers={"SG":"sg","PL":"pl"};sep=";"
 else:
  common={"VerbForm=Part"};genders={"Gender=Masc":"m","Gender=Fem":"f"};numbers={"Number=Sing":"sg","Number=Plur":"pl"};sep="|"
 for line in path.open(encoding="utf-8"):
  columns=line.rstrip("\r\n").split("\t")
  if len(columns)!=3:continue
  first,second,tags=columns
  lemma,surface=(first,second) if lang=="es" else (second,first)
  tagset=set(tags.split(sep))
  gender=tagset&genders.keys();number=tagset&numbers.keys()
  if len(gender)!=1 or len(number)!=1 or tagset!=common|gender|number:continue
  cell=(genders[next(iter(gender))],numbers[next(iter(number))])
  lemma=norm(lemma).casefold();surface=norm(surface).casefold()
  if lemma in lemmas and surface.isalpha():forms[lemma][cell].add(surface)
 return forms

def singular_imperatives(path,lang):
 forms=collections.defaultdict(lambda:collections.defaultdict(set))
 with path.open(encoding="utf-8") as source:
  for line in source:
   fields=line.rstrip("\r\n").split("\t")
   if len(fields)!=3:continue
   a,b,features=fields
   if lang=="es":
    lemma,surface=a,b
    tags=set(features.split(";"))
    if not {"V","POS","IMP","2","SG"}<=tags:continue
    register=tags&{"FORM","INFM"}
    if len(register)!=1 or len(tags)!=6:continue
    person="3" if "FORM" in register else "2"
   else:
    surface,lemma=a,b
    tags=set(features.split("|"))
    if {"Mood=Imp","Number=Sing","VerbForm=Fin","Person=2"}==tags:person="2"
    elif {"Mood=Imp","Number=Sing","VerbForm=Fin","Person=3"}==tags:person="3"
    else:continue
   if surface.isalpha():forms[norm(lemma).casefold()][person].add(norm(surface).casefold())
 return forms

def language_names(path):
 """Single-word CLDR language labels, not nationality adjectives.
 Language codes supply the cross-locale identity; no fuzzy pairing."""
 labels={}
 for entry in ElementTree.parse(path).findall("./localeDisplayNames/languages/language"):
  code=entry.get("type","");name=norm(entry.text or "")
  if entry.get("alt") or len(code) not in (2,3) or not code.isascii() or not code.islower() or not code.isalpha():continue
  if name.isalpha() and name==name.casefold():labels[code]=name
 counts=collections.Counter(labels.values())
 return {code:name for code,name in labels.items() if counts[name]==1}

def language_object_evidence(lines,lang,labels):
 """Attested object of a language-selecting verb with no ambiguous
 personal a, modifiers or non-language semantic head."""
 verbs={"hablar":"speak_language","aprender":"learn","estudiar":"study_obj"} if lang=="es" else {"falar":"speak_language","aprender":"learn","estudar":"study_obj"}
 observed=set();nodes={}
 def collect():
  children=collections.defaultdict(list)
  for row in nodes.values():
   if row[6].isdigit():children[int(row[6])].append(row)
  for i,n in nodes.items():
   label=norm(n[1]).casefold()
   if label not in labels or norm(n[2]).casefold()!=label or n[7]!="obj" or n[3]!="NOUN" or not n[6].isdigit():continue
   feats=set(n[5].split("|"))
   if not {"Gender=Masc","Number=Sing"}<=feats:continue
   v=nodes.get(int(n[6]))
   if not v or v[3]!="VERB" or norm(v[2]).casefold() not in verbs:continue
   if any(d[7]!="det" or d[3]!="DET" or norm(d[1]).casefold()!=("el" if lang=="es" else "o") for d in children[i]):continue
   observed.add((label,verbs[norm(v[2]).casefold()]))
 for line in lines:
  if not line.strip():collect();nodes={};continue
  if line.startswith("#"):continue
  row=line.rstrip("\r\n").split("\t")
  if len(row)==10 and row[0].isdigit():nodes[int(row[0])]=row
 collect();return observed

def territory_names(path):
 labels={}
 for entry in ElementTree.parse(path).findall("./localeDisplayNames/territories/territory"):
  code=entry.get("type","")
  name=norm(entry.text or "")
  if entry.get("alt") or len(code)!=2 or not code.isascii() or not code.isupper():continue
  # This contract covers single-token proper locations, with capitalization
  # distinguishing names from ordinary nouns with the same spelling.
  if name.isalpha() and name[0].isupper():labels[code]=name
 counts=collections.Counter(name.casefold() for name in labels.values())
 return {code:name for code,name in labels.items() if counts[name.casefold()]==1}

def geographical_article_evidence(path,lang,labels):
 """Record article form only for explicit spatial case on a proper name."""
 patterns={"es":({"en","de","a"},{"el":"m","la":"f"}),
           "pt-BR":({"em","de","a","para"},{"o":"m","a":"f"})}
 cases,articles=patterns[lang]
 observed=collections.defaultdict(set)
 def collect(nodes):
  children=collections.defaultdict(list)
  for row in nodes.values():
   if row[6].isdigit():children[int(row[6])].append(row)
  for i,root in nodes.items():
   label=norm(root[1])
   if root[3]!="PROPN" or label not in labels or root[7].split(":")[0] not in {"obl","nmod"}:continue
   deps=children[i]
   case=[d for d in deps if d[7]=="case" and d[3]=="ADP"]
   if len(case)!=1 or case[0][2] not in cases:continue
   if any(d[7].split(":")[0] in {"flat","compound","fixed","conj","nummod","amod","appos","acl"} for d in deps):continue
   det=[d for d in deps if d[7]=="det"]
   if not det:observed[label].add("-")
   elif len(det)==1 and det[0][1].casefold() in articles:observed[label].add(articles[det[0][1].casefold()])
   else:observed[label].add("unsupported")
 nodes={}
 with path.open(encoding="utf-8") as lines:
  for line in lines:
   if not line.strip():
    collect(nodes);nodes={};continue
   if line.startswith("#"):continue
   row=line.rstrip("\r\n").split("\t")
   if len(row)==10 and row[0].isdigit():nodes[int(row[0])]=row
 collect(nodes)
 return observed

def main():
 assert nominal_cell_compatibility({("f","sg"):{"x"}},{("m","sg"):{"y"}},"noun")=={"sg"}
 assert not nominal_cell_compatibility({("f","pl"):{"xs"}},{("m","sg"):{"y"}},"noun")
 assert not nominal_cell_compatibility({("f","sg"):{"x"},("m","sg"):{"x"}},{("m","sg"):{"y"}},"noun")
 assert not nominal_cell_compatibility({("m","sg"):{"x"}},{("m","sg"):{"y","z"}},"adj")
 assert nominal_cell_compatibility({("m","sg"):{"x"},("f","sg"):{"xf"}},{("m","sg"):{"y"}},"adj")=={("m","sg")}
 example={"artifact":{"a"},"food":{"b","c"}}
 example_index={("artifact",frozenset({"a"})):{"object_a"},("food",frozenset({"b","c"})):{"food_b"}}
 assert contextual_plan(example,example_index)=={"artifact":"object_a","food":"food_b"}
 assert contextual_plan(example,{("artifact",frozenset({"a"})):{"object_a"}}) is None
 assert contextual_plan(example,{**example_index,("food",frozenset({"b","c"})):{"food_b","food_c"}}) is None
 assert contextual_plan(example,{**example_index,("food",frozenset({"b","c"})):{"object_a"}}) is None
 assert corroborated_target(["a","b"],{"target_lemma":"b"})==("b",True)
 assert corroborated_target(["a","b"],{"target_lemma":"c"})==(None,False)
 assert corroborated_target(["a","b"],None)==(None,False)
 assert corroborated_target([],{"target_lemma":"a"})==(None,False)
 assert corroborated_target(["a"],{"target_lemma":"b"})==("a",False)
 assert corroborated_target(["a","b"],{"targets":{"b":["entry"],"c":["entry"]}})==("b",True)
 assert corroborated_target(["a","b"],{"targets":{"a":["entry"],"b":["entry"]}})==(None,False)
 p=argparse.ArgumentParser();p.add_argument("--cache",type=Path,required=True);p.add_argument("--out",type=Path,required=True);p.add_argument("--download",action="store_true");p.add_argument("--direct-lexicon",type=Path);a=p.parse_args()
 audit=acquire(a.cache,a.download);a.out.mkdir(parents=True,exist_ok=True)
 direct_pairs=[];direct_index={};relation_index={}
 if a.direct_lexicon:
  raw=a.direct_lexicon.read_bytes()
  if len(raw)>32_000_000:raise ValueError("direct lexicon size")
  direct_document=json.loads(raw)
  assert direct_document["schema"]==1 and len(direct_document["sources"])==2
  direct_pairs=direct_document["pairs"];assert len(direct_pairs)<=50000
  for l in ("es","pt-BR"):
   keys=[(x[l],x["pos"]) for x in direct_pairs]
   assert len(keys)==len(set(keys)) and all(k[0].isalpha() and k[1] in ("n","a","v") for k in keys)
  directional=direct_document.get("directional",[])
  assert len(directional)<=50000
  for record in directional:
   sl,tl=record["source_language"],record["target_language"]
   assert (sl,tl) in (("es","pt-BR"),("pt-BR","es"))
   lemma,target,pos=record["source_lemma"],record["target_lemma"],record["pos"]
   assert lemma.isalpha() and target.isalpha() and pos in ("n","a","v")
   assert record["source_entry"] and record["source_senses"]
   key=(sl,lemma,pos)
   assert key not in direct_index
   direct_index[key]=record
  relations=direct_document.get("relations",[])
  assert len(relations)<=100000
  for record in relations:
   sl,tl=record["source_language"],record["target_language"]
   lemma,pos,targets=record["source_lemma"],record["pos"],record["targets"]
   assert (sl,tl) in (("es","pt-BR"),("pt-BR","es")) and lemma.isalpha() and pos in ("n","a","v")
   assert targets and all(t.isalpha() and owners and all(isinstance(x,str) and x for x in owners) for t,owners in targets.items())
   key=(sl,lemma,pos)
   assert key not in relation_index
   relation_index[key]=record
  audit.append({"id":"dbnary-direct-derived","sha256":digest(raw),"bytes":len(raw),"sources":direct_document["sources"],"method":direct_document["method"]})
 panlex_index={};apertium_index={}
 def corroboration(sl,lemma,pos):
  return direct_index.get((sl,lemma,pos)) or relation_index.get((sl,lemma,pos)) or panlex_index.get((sl,lemma,pos)) or apertium_index.get((sl,lemma,pos))
 direct_verb_targets={l:{x[l]:x["pt-BR" if l=="es" else "es"] for x in direct_pairs if x["pos"]=="v"} for l in ("es","pt-BR")}
 # Unique directional dictionary records need not be reciprocal.
 for (sl,lemma,pos),record in sorted(direct_index.items()):
  if pos=="v":
   target=record["target_lemma"]
   assert lemma not in direct_verb_targets[sl] or direct_verb_targets[sl][lemma]==target
   direct_verb_targets[sl][lemma]=target
 specs={};maps=[];seen=set()
 for sl,tl,name in (("es","pt-BR","es-ptBR"),("pt-BR","es","ptBR-es")):
  for src,tgt,lemma,translation,sp,tp,objects,note in rows(HERE/(name+".tsv"),8):
   if (sl,src) in seen:raise ValueError("duplicate directional mapping")
   seen.add((sl,src))
   for l,i,lem,pos in ((sl,src,lemma,sp),(tl,tgt,translation,tp)):
    v=(norm(lem),pos)
    if (l,i) in specs and specs[l,i]!=v:raise ValueError("conflicting sense")
    specs[l,i]=v
   maps.append((sl,src,tl,tgt,lemma,translation,sp,tp,objects,note))
 wn_data={"es":wn(a.cache/"wn-es","spa"),"pt-BR":wn(a.cache/"wn-pt","por")}
 # PanLex has no normalized POS or exhaustive senses. Only exact
 # independently documented complete WordNet sense inventories may
 # corroborate an already eligible target. This is not free lexical
 # transfer, frequency ranking or a substitute for contextual review.
 panlex=panlex_edges(a.cache/"panlex-es-archive")
 panlex_relations=collections.defaultdict(dict)
 for (es,pt),uris in sorted(panlex.items()):
  for pos in ("n","a","v"):
   ss=wn_data["es"].get((es,pos),set());ts=wn_data["pt-BR"].get((pt,pos),set())
   if not ss or ss!=ts:continue
   witnesses=[{"es_entry":s,"pt_entry":t} for s,t in sorted(uris)]
   panlex_relations["es",es,pos][pt]=witnesses
   panlex_relations["pt-BR",pt,pos][es]=witnesses
 for (sl,lemma,pos),targets in sorted(panlex_relations.items()):
  panlex_index[sl,lemma,pos]={"source_language":sl,"source_lemma":lemma,"pos":pos,"targets":targets,"source":"PanLex-20191001 TIAD es-pt member","method":"complete equal independently documented WordNet sense inventories; no independent sense claim from untyped PanLex edges"}
 audit.append({"id":"panlex-derived-corroboration","edge_count":len(panlex),"eligible_records":len(panlex_index),"method":"explicit single-word bilingual edge plus exact same POS and complete WordNet senses"})
 # Apertium is a second typed dictionary, not exhaustive sense evidence.
 # It may select an already eligible complete-sense target only if its
 # entire simple directional relation set is unique and independently
 # documented WordNet inventories are identical.
 ap_edges=apertium_relations(a.cache/"apertium-bilingual")
 linkage_witnesses=apertium_linkage_witnesses(a.cache/"apertium-bilingual")
 for (sl,lemma,pos),targets in sorted(ap_edges.items()):
  if len(targets)!=1:continue
  target=next(iter(targets))
  if target=="!unsupported":continue
  tl="pt-BR" if sl=="es" else "es"
  senses=wn_data[sl].get((lemma,pos),set())
  if not senses or senses!=wn_data[tl].get((target,pos),set()):continue
  apertium_index[sl,lemma,pos]={"source_language":sl,"source_lemma":lemma,"pos":pos,"targets":{target:sorted(targets[target])},"source":"Apertium pinned bilingual dictionary main section entry indices","method":"unique explicit Brazilian directional lemma relation; exact complete WordNet senses"}
 audit.append({"id":"apertium-derived-corroboration","entries":len(ap_edges),"eligible_records":len(apertium_index),"method":"explicit Brazilian locale directional lexical witnesses; no executable or probabilistic components"})
 # Preserve only raw PanLex edges that corroborate a complete
 # directional DBnary entry. These remain untyped until the latter
 # supplies the POS and independently attested morphology is checked.
 cross_dictionary_edges={}
 for (sl,lemma,pos),record in direct_index.items():
  target=record["target_lemma"]
  pair=(lemma,target) if sl=="es" else (target,lemma)
  if pair in panlex:
   cross_dictionary_edges[sl,lemma,pos]=[{"es_entry":s,"pt_entry":t} for s,t in sorted(panlex[pair])]
  # A typed Apertium witness may corroborate a complete DBnary record
  # even when the independent untyped PanLex aggregation omits it.
  ap=ap_edges.get((sl,lemma,pos),{})
  if set(ap)=={target}:
   cross_dictionary_edges.setdefault((sl,lemma,pos),[]).append({"apertium_main_section_entries":sorted(ap[target]),"source_revision":"0a678afe063cc7243d2fab0495867d719d497efb","locale":"pt-BR"})
 # Keep explicitly typed directional verb witnesses; no lexical entries
 # are created from this table without an independent sense partition.
 role_apertium={k:v for k,v in ap_edges.items() if k[2]=="v" and "!unsupported" not in v and len(v)==1}
 lexical_apertium={k:v for k,v in ap_edges.items() if k[2] in {"n","a"} and "!unsupported" not in v and len(v)==1}
 contextual_apertium={k:v for k,v in ap_edges.items() if k[2]=="n" and "!unsupported" not in v}
 # Keep independent literal bilingual witnesses for the late contextual
 # compiler. Unlike the earlier global-sense filters, these edges can
 # only be used inside an already licensed directional argument domain.
 contextual_consensus=collections.defaultdict(dict)
 for (sl,lex,short),targets in sorted(contextual_apertium.items()):
  if short!="n":continue
  full=direct_index.get((sl,lex,short))
  explicit=relation_index.get((sl,lex,short),{}).get("targets",{})
  for other,indices in sorted(targets.items()):
   if not other.isalpha():continue
   if full and full["target_lemma"]!=other:continue
   pair=(lex,other) if sl=="es" else (other,lex)
   witnesses={"apertium_main_section_entries":sorted(indices)}
   if pair in panlex:witnesses["panlex_entries"]=[list(v) for v in sorted(panlex[pair])]
   if other in explicit:witnesses["dbnary_relation_entries"]=sorted(explicit[other])
   if full and full["target_lemma"]==other:witnesses["dbnary_complete_source_entry"]=full
   if len(witnesses)<2:continue
   contextual_consensus[sl,lex][other]=witnesses
 del ap_edges
 del panlex
 # The old Portuguese dictionary alone cannot license contemporary
 # spelling. Require at least one independently annotated modern corpus.
 ap_morph={};ap_commands={}
 for l,key in (("es","apertium-es-morphology"),("pt-BR","apertium-pt-morphology")):
  ap_morph[l],ap_commands[l]=apertium_morphological_cells(ElementTree.parse(a.cache/key).getroot(),l)
  audit.append({"id":key+"-derived","nominal_cells":len(ap_morph[l]["nominal"]),
      "finite_cells":len(ap_morph[l]["finite"]),"method":"literal bidirectional lemma/feature paths; modern corpus corroboration required"})
 test_root=ElementTree.fromstring('<dictionary><pardefs><pardef n="regular"><e><p><l>s</l><r><s n="n"/><s n="f"/><s n="pl"/></r></p></e><e><p><l/><r><s n="n"/><s n="f"/><s n="sg"/></r></p></e></pardef></pardefs><section id="main" type="standard"><e lm="casa"><i>casa</i><par n="regular"/></e><e lm="forma" r="LR"><i>forma</i><par n="regular"/></e><e lm="bola" v="pt"><i>bola</i><par n="regular"/></e></section></dictionary>')
 test_cells,_=apertium_morphological_cells(test_root,"pt-BR")
 assert {k:v[0] for k,v in test_cells["nominal"].items()}=={("casa","noun","f","sg"):"casa",("casa","noun","f","pl"):"casas"}
 assert independently_supported_cells([{"x":{"a"}},{}],("A","B"),{"x":("a",[])},"C")=={"x":("a",("A","C"))}
 assert not independently_supported_cells([{"x":{"a"}},{"x":{"b"}}],("A","B"),{"x":("a",[])},"C")
 verb_frames,wordnet_license=wordnet_intransitive_frames(a.cache/"princeton-wn30")
 possible_iv=wordnet_generic_subject_frames(a.cache/"princeton-wn30")
 possible_vt=wordnet_generic_subject_frames(a.cache/"princeton-wn30",8)
 simple_role_frames=wordnet_simple_role_partitions(a.cache/"princeton-wn30")
 assert simple_role_partition({"a","b"},{"a":{1},"b":{8}},"vi")=={"a":{1}}
 assert simple_role_partition({"a","b"},{"a":{1}},"vi") is None
 assert simple_role_partition({"a","b"},{"a":{2,8},"b":{11}},"vt")=={"a":{8},"b":{11}}
 noun_classes=wordnet_noun_classes(a.cache/"princeton-wn30")
 transitive_frames=wordnet_physical_transitive_frames(a.cache/"princeton-wn30")
 # A documented multi-sense verb may be usable without choosing a
 # sense if its destination covers all readings and all share the same
 # syntactic frame and lexicographer category. Keep independent
 # intransitive and physical-transitive inventories.
 with zipfile.ZipFile(a.cache/"princeton-wn30") as z:
  verb_lexfiles={parts[0]+"-v":int(parts[1]) for line in z.read("wordnet/data.verb").decode("ascii").splitlines()
    if line and line[0].isdigit() for parts in [line.split("|",1)[0].split()]}
 def frame_signature(senses):
  if not senses:return None
  files={verb_lexfiles.get(s) for s in senses}
  if None in files or len(files)!=1:return None
  lex=next(iter(files))
  if all(s in verb_frames for s in senses):return ("vi",lex,())
  if all(s in transitive_frames for s in senses):
   classes={transitive_frames[s][1] for s in senses}
   if len(classes)==1:return ("vt",lex,next(iter(classes)))
  return None
 auto_verb_lemmas={};auto_transitive_lemmas={};covered_verbs={}
 for l in ("es","pt-BR"):
  excluded={lemma.casefold() for (lang,_),(lemma,pos) in specs.items() if lang==l and pos.startswith("v")}|{"ir","querer","poder"}
  auto_verb_lemmas[l]={lemma:next(iter(synsets)) for (lemma,pos),synsets in wn_data[l].items()
    if pos=="v" and len(synsets)==1 and next(iter(synsets)) in verb_frames and lemma.isalpha() and lemma.endswith(("ar","er","ir")) and lemma not in excluded}
  auto_transitive_lemmas[l]={lemma:next(iter(synsets)) for (lemma,pos),synsets in wn_data[l].items()
    if pos=="v" and len(synsets)==1 and next(iter(synsets)) in transitive_frames and lemma.isalpha() and lemma.endswith(("ar","er","ir")) and lemma not in excluded}
  covered_verbs[l]={}
  for (lemma,pos),senses in wn_data[l].items():
   if pos!="v" or lemma in excluded or not lemma.isalpha() or not lemma.endswith(("ar","er","ir")):continue
   sig=frame_signature(senses)
   if sig:covered_verbs[l][lemma]=(frozenset(senses),sig)
 # The UD data is existing annotation, not a runtime statistical tagger.
 # Only grammatical lemma-relation pairs enter the research derivative.
 ud_objects={l:collections.defaultdict(set) for l in ("es","pt-BR")}
 ud_intransitives={l:set() for l in ("es","pt-BR")}
 ud_object_sources=collections.defaultdict(set);ud_iv_sources=collections.defaultdict(set)
 ud_subject_sources=collections.defaultdict(set)
 ud_subjects={l:collections.defaultdict(set) for l in ("es","pt-BR")}
 ud_speaker_sources=collections.defaultdict(set)
 ud_speakers={l:collections.defaultdict(set) for l in ("es","pt-BR")}
 ud_corpus_stats={}
 for l,key in (("es","ud-es-train"),("es","ud-es-ancora-train"),("pt-BR","ud-pt-train"),("pt-BR","ud-pt-porttinari-train")):
  with (a.cache/key).open(encoding="utf-8") as source:objects=ud_object_annotations(source)
  with (a.cache/key).open(encoding="utf-8") as source:intransitives=ud_intransitive_annotations(source)
  with (a.cache/key).open(encoding="utf-8") as source:subjects=ud_nominal_subject_annotations(source)
  with (a.cache/key).open(encoding="utf-8") as source:speakers=ud_explicit_first_person_frames(source,l)
  for (verb,pos),pronouns in speakers.items():
   ud_speakers[l][verb,pos].update(pronouns)
   for pron in pronouns:ud_speaker_sources[l,verb,pos,pron].add(key)
  for (verb,pos),nouns in subjects.items():
   ud_subjects[l][verb,pos].update(nouns)
   for noun in nouns:ud_subject_sources[l,verb,pos,noun].add(key)
  for verb,nouns in objects.items():
   ud_objects[l][verb].update(nouns)
   for noun in nouns:ud_object_sources[l,verb,noun].add(key)
  ud_intransitives[l].update(intransitives)
  for verb in intransitives:ud_iv_sources[l,verb].add(key)
  ud_corpus_stats[key]={"object_verb_lemmas":len(objects),"object_pairs":sum(map(len,objects.values())),"intransitive_verb_lemmas":len(intransitives)}
 ud_candidates={l:{lemma for lemma in ud_objects[l] if lemma.endswith(("ar","er","ir")) and (wn_data[l].get((lemma,"v")) or lemma in direct_verb_targets[l])} for l in ("es","pt-BR")}
 ud_iv_candidates={l:{lemma for lemma in ud_intransitives[l] if lemma.endswith(("ar","er","ir")) and wn_data[l].get((lemma,"v")) and wn_data[l][lemma,"v"]<=possible_iv} for l in ("es","pt-BR")}
 # Load the morphology of additional actually observed intransitive
 # lemmas without widening any of the older admission selectors.
 role_iv_candidates={l:{v for v in ud_intransitives[l] if v.endswith(("ar","er","ir")) and wn_data[l].get((v,"v"))} for l in ("es","pt-BR")}
 role_requested={l:set() for l in ("es","pt-BR")}
 for (sl,lex,short),targets in sorted(role_apertium.items()):
  tl="pt-BR" if sl=="es" else "es";other=next(iter(targets))
  if wn_data[sl].get((lex,"v")) and wn_data[tl].get((other,"v")):
   role_requested[sl].add(lex);role_requested[tl].add(other)
 for (sl,lex,short),record in sorted(direct_index.items()):
  if short=="v" and (sl,lex,short) in cross_dictionary_edges:
   role_requested[sl].add(lex);role_requested[record["target_language"]].add(record["target_lemma"])
 # Synthetic structural fixture: an ordinary direct object is recorded;
 # an indirect object or a reflexive/passive marker is not.
 sample=["1\tX\tx\tPRON\t_\t_\t2\tnsubj\t_\t_","2\tY\ty\tVERB\t_\t_\t0\troot\t_\t_","3\tZ\tz\tNOUN\t_\t_\t2\tobj\t_\t_"]
 assert ud_object_annotations(sample)=={"y":{"z"}}
 assert not ud_object_annotations([*sample,"4\tW\tw\tPRON\t_\t_\t2\texpl:pv\t_\t_"])
 assert not ud_object_annotations([*sample[:2],sample[2].replace("\tobj\t","\tiobj\t")])
 iv_sample=[sample[0],sample[1].replace("\tVERB\t_\t_\t","\tVERB\t_\tVerbForm=Fin\t")]
 assert ud_intransitive_annotations(iv_sample)=={"y"}
 assert not ud_intransitive_annotations([*iv_sample,sample[2]])
 assert not ud_intransitive_annotations([*iv_sample,sample[2].replace("\tobj\t","\tobl\t")])
 assert not ud_intransitive_annotations([iv_sample[1]])
 nominal_sample=[iv_sample[0].replace("PRON","NOUN"),iv_sample[1]]
 assert ud_nominal_subject_annotations(nominal_sample)=={("y","vi"):{"x"}}
 assert ud_nominal_subject_annotations([*nominal_sample,sample[2]])=={("y","vt"):{"x"}}
 assert not ud_nominal_subject_annotations(iv_sample)
 assert not ud_nominal_subject_annotations([*nominal_sample,sample[2].replace("\tobj\t","\tiobj\t")])
 # Finite, same-subject auxiliary constructions. Their fixed lexical
 # components are authored, and the finite surface comes from the sources.
 extended_aux={
  "es":(("obligation","tener"," que"),("cessative","dejar"," de"),("recent","acabar"," de"),("continuative","seguir",""),("know_how","saber","")),
  "pt-BR":(("obligation","ter"," que"),("obligation","ter"," de"),("cessative","deixar"," de"),("recent","acabar"," de"),("continuative","continuar",""),("know_how","saber","")),
 }
 extra_aux_lemmas={lang:{lemma for _,lemma,_ in entries} for lang,entries in extended_aux.items()}
 verb_forms={};nom_forms={};morph_stats={"independent_ud_corpora":ud_corpus_stats}
 imperatives={l:set() for l in ("es","pt-BR")}
 for l,key in (("es","spa"),("pt-BR","por")):
  requested={lemma.casefold() for (lang,i),(lemma,pos) in specs.items() if lang==l}
  requested.update(("ir","querer","poder","haber" if l=="es" else "ter"))
  requested.update(extra_aux_lemmas[l])
  requested.update(auto_verb_lemmas[l])
  requested.update(auto_transitive_lemmas[l])
  requested.update(covered_verbs[l])
  requested.update(ud_candidates[l])
  requested.update(ud_iv_candidates[l])
  requested.update(role_iv_candidates[l])
  requested.update(role_requested[l])
  verb_forms[l],nom_forms[l],morph_stats[l]=unimorph(a.cache/key,requested,l,imperatives[l])
 pt_nom,pt_nom_stats=portilex(a.cache/"portilex-nouns","noun")
 pt_adj,pt_adj_stats=portilex(a.cache/"portilex-adjectives","adj")
 pt_nom.update(pt_adj)
 morph_stats["pt_BR_PortiLexicon_nouns"]=pt_nom_stats

 morph_stats["pt_BR_PortiLexicon_adjectives"]=pt_adj_stats
 # Brazilian Portuguese source policy applies to all finite cells, not
 # selected evaluation sentences. Validate imported UniMorph variants
 # against separately published BR UD morphology. Where they disagree,
 # use the BR-attested cell (retain all readings, generation abstains on
 # multiple surfaces). Unattested UniMorph cells are withheld.
 # Example discovered in an audit: concatenated "estamosestámos".
 requested_pt={lemma.casefold() for (l,i),(lemma,pos) in specs.items() if l=="pt-BR" and pos.startswith("v")}|{"ir","querer","poder"}|set(auto_verb_lemmas["pt-BR"])|set(auto_transitive_lemmas["pt-BR"])|set(covered_verbs["pt-BR"])|ud_candidates["pt-BR"]|ud_iv_candidates["pt-BR"]

 requested_pt.update(extra_aux_lemmas["pt-BR"]|{"ter"}|role_iv_candidates["pt-BR"]|role_requested["pt-BR"])
 pt_general,pt_finite_stats=portilex_finite((a.cache/"portilex-verbs",),requested_pt,imperatives["pt-BR"])
 pt_aux,pt_aux_stats=portilex_finite((a.cache/"portilex-aux",),requested_pt,imperatives["pt-BR"])
 original=verb_forms["pt-BR"];pt_finite={};pt_conflicts=[]
 for cell in sorted(set(original)|set(pt_general)|set(pt_aux)):
  old=original.get(cell,set());general=pt_general.get(cell,set());aux=pt_aux.get(cell,set())
  # Dedicated AUX paradigm is the more specific source for auxiliary
  # lemmas; preserve every attested reading within that cell. Otherwise
  # prefer cross-source agreement when available, not arbitrary ordering.
  br=aux or general
  # Locale policy: written standard Brazilian Portuguese, not informal
  # contractions of estar (tô, tá, tamos, tava, etc.). Apply to all
  # attested cells, only when a full estar form is also attested.
  standard_filter=False
  if cell[0]=="estar":
   full={surface for surface in br if surface.startswith("est")}
   if full and br-full and all(surface.startswith("t") for surface in br-full):
    br=full;standard_filter=True;pt_finite_stats["standard_estar_cells"]+=1
  common=br&old
  chosen=common or br
  if chosen:pt_finite[cell]=chosen
  if old==general==aux or (not aux and old==general):pt_finite_stats["agreeing_cells"]+=1
  else:
   reason="dedicated_aux_source" if aux else "cross_source_agreement" if common else "BR_attested_replaces_differing_cell" if old and br else "BR_attested_supplement" if br else "withhold_no_BR_attestation"
   pt_conflicts.append({"cell":list(cell),"unimorph":sorted(old),"portilex_verb":sorted(general),"portilex_aux":sorted(aux),"chosen":sorted(chosen),"decision":reason,"standard_estar_filter":standard_filter})
   pt_finite_stats[reason]+=1
 assert pt_finite.get(("estar","1","pl","present"))=={"estamos"}, f"BR estar paradigm integrity: {pt_finite.get(('estar','1','pl','present'))!r}"
 verb_forms["pt-BR"]=pt_finite
 morph_stats["pt_BR_PortiLexicon_finite"]=pt_finite_stats
 morph_stats["pt_BR_PortiLexicon_aux"]=pt_aux_stats
 # Historical source supplements missing *cells* only, never overrides a
 # currently attested form. No generated paradigm is masqueraded as data.
 historical,historical_nom,historical_stats=unimorph(a.cache/"spa-historical",{lemma.casefold() for (l,i),(lemma,pos) in specs.items() if l=="es"}|{"ir","querer","poder"}|set(auto_verb_lemmas["es"])|set(auto_transitive_lemmas["es"])|set(covered_verbs["es"])|ud_candidates["es"]|ud_iv_candidates["es"]|extra_aux_lemmas["es"]|role_requested["es"],"es",imperatives["es"])
 historical_cells=set()
 for cell,values in sorted(historical.items()):
  if cell not in verb_forms["es"]:
   verb_forms["es"][cell]=values;historical_cells.add(cell)
 morph_stats["es_historical"]=historical_stats
 morph_stats["es_historical"]["filled_missing_cells"]=len(historical_cells)
 # Standard Spanish tuteo: when a cell contains a regular unaccented
 # standard form plus exactly its final-vowel-stressed voseo counterpart,
 # retain the standard form. Do not choose on frequency or remove an
 # accent from a form with no attested counterpart.
 tuteo_count=0
 for cell,values in verb_forms["es"].items():
  lemma,person,number,tense=cell
  if person!="2" or number!="sg" or tense not in ("present","subj_present") or len(values)!=2:continue
  if not lemma.endswith(("ar","er","ir")):continue
  standard=lemma[:-2]+(("as" if lemma.endswith("ar") else "es") if tense=="present" else ("es" if lemma.endswith("ar") else "as"))
  voseo=standard[:-2]+("ás" if standard.endswith("as") else "és")
  if values=={standard,voseo}:verb_forms["es"][cell]={standard};tuteo_count+=1
 # Irregular copula counterparts follow the same tuteo policy:
 # when the cell is exactly the standard/voseo pair, retain the
 # standard form so second-person generation is unambiguous.
 for lemma,tense,standard,voseo in (("ser","present","eres","sos"),("ser","subj_present","seas","seás")):
  cell=(lemma,"2","sg",tense)
  if verb_forms["es"].get(cell)=={standard,voseo}:
   verb_forms["es"][cell]={standard};tuteo_count+=1
 morph_stats["es"]["explicit_regular_tuteo_cells"]=tuteo_count
 # Explicit, lexically attested regular finite -ir paradigm. Spanish
 # escribir has an irregular participle, which is NOT in this grammar.
 # Generate only absent finite cells, never overwrite source attestations.
 # The lexical equivalence itself must still pass the WordNet gate.
 derived_cells=set()
 for lemma in ("escribir",):
  stem=lemma[:-2]
  endings={
   "present":("o","es","e","imos","en"),
   "past":("í","iste","ió","imos","ieron"),
   "imperfect":("ía","ías","ía","íamos","ían"),
   "future":("é","ás","á","emos","án"),
   "conditional":("ía","ías","ía","íamos","ían"),
   "subj_present":("a","as","a","amos","an")}
  for tense,suffixes in endings.items():
   for (person,number),ending in zip((("1","sg"),("2","sg"),("3","sg"),("1","pl"),("3","pl")),suffixes):
    cell=(lemma,person,number,tense)
    if cell not in verb_forms["es"]:
     verb_forms["es"][cell]={(lemma if tense in ("future","conditional") else stem)+ending};derived_cells.add(cell)
 morph_stats["es"]["authored_regular_finite_cells"]=len(derived_cells)
 # Original explicit grammatical rules, not imported UniMorph rows.
 # querer: present stem alternation, strong preterite and irregular future.
 # Standard tuteo; fill missing cells only, preserve source attestations.
 # Reference: https://www.asale.org/ (Diccionario panhispánico de dudas,
 # modelos de conjugación verbal); lexical auxiliary sense is authored.
 derived_aux_cells=set()
 persons=(("1","sg"),("2","sg"),("3","sg"),("1","pl"),("3","pl"))
 for tense,stems,suffixes in (
  ("present",("quier","quier","quier","quer","quier"),("o","es","e","emos","en")),
  ("past",("quis",)*5,("e","iste","o","imos","ieron")),
  ("imperfect",("quer",)*5,("ía","ías","ía","íamos","ían")),
  ("future",("querr",)*5,("é","ás","á","emos","án"))):
  for (person,number),stem,suffix in zip(persons,stems,suffixes):
   cell=("querer",person,number,tense)
   if cell not in verb_forms["es"]:
    verb_forms["es"][cell]={stem+suffix};derived_aux_cells.add(cell)
 morph_stats["es"]["authored_irregular_auxiliary_cells"]=len(derived_aux_cells)
 formset=set();provenance=collections.Counter();evidence=[];form_origins={}
 def add(l,i,pos,p,n,g,t,surface,origin):
  row=(l,i,pos,p,n,g,t,norm(surface))
  if row not in formset:formset.add(row);provenance[origin]+=1;form_origins[row]=origin
 # Keep the two directional source files independent; do not infer reverse
 # mappings. A candidate with no shared synset is withheld, not invented.
 accepted=[];rejected=[]
 for sl,src,tl,tgt,lemma,translation,sp,tp,objects,note in maps:
  pos="v" if sp.startswith("v") else "n" if sp=="noun" else "a"
  syn=sorted(wn_data[sl].get((lemma.casefold(),pos),set())&wn_data[tl].get((translation.casefold(),pos),set()))
  row={"source_language":sl,"source_id":src,"target_id":tgt,"source_lemma":lemma,"target_lemma":translation,"shared_synsets":syn,"curated_context":note}
  if not syn:rejected.append({**row,"reason":"no_shared_wordnet_synset"});continue
  accepted.append((sl,src,tl,tgt,sp,tp,objects));evidence.append(row)
 active={(l,i) for sl,src,tl,tgt,*_ in accepted for l,i in ((sl,src),(tl,tgt))}
 nominals={r[0]:r for r in rows(HERE/"nominals.tsv",7)}
 adjectives={r[0]:r for r in rows(HERE/"adjectives.tsv",10)}
 for (l,i),(lemma,pos) in sorted(specs.items()):
  if (l,i) not in active:continue
  concept=i.split("_",1)[1]
  if pos.startswith("v"):
   for (lem,p,n,t),surfaces in sorted(verb_forms[l].items()):
    if lem!=lemma.casefold():continue
    # Multiple source readings survive as separate forms. Multiple target
    # surfaces will abstain rather than select a statistical preference.
    for surface in sorted(surfaces):add(l,i,pos,p,n,"-",t,surface,"PortiLexicon-UD_finite" if l=="pt-BR" else "authored_regular_finite_paradigm" if l=="es" and (lem,p,n,t) in derived_cells else "UniMorph_historical" if l=="es" and (lem,p,n,t) in historical_cells else "UniMorph")
   # Certified irregular tú imperatives with distinct surfaces
   # (sal, haz, di...): runtime forms with imperative tense,
   # limited to the closed irregular lemma set and lexical verbs.
   if l=="es" and pos in ("vi","vt","vp"):
    for surface in {"decir":{"di"},"hacer":{"haz"},"ir":{"ve"},"poner":{"pon"},"salir":{"sal"},"tener":{"ten"},"venir":{"ven"},"ver":{"ve"},"saber":{"sé"}}.get(lemma.casefold(),set()):
     add(l,i,pos,"2","sg","-","imperative",surface,"authored_irregular_imperative")
  elif pos=="noun":
   r=nominals[concept];base,g,plural=r[1:4] if l=="es" else r[4:7]
   if g=="mf":assert r[2]==r[5]=="mf","unpaired common-gender paradigm"
   for gender in g:
    for n,surface in (("sg",base),("pl",plural)):
     attested=surface in nom_forms[l].get((lemma.casefold(),pos,gender,n),set())
     brazil=l=="pt-BR" and surface in pt_nom.get((lemma.casefold(),pos,gender,n),set())
     origin="PortiLexicon-UD" if brazil else "UniMorph" if attested else "authored_nominal_form"
     add(l,i,pos,"-",n,gender,"-",surface,origin)
  elif pos=="adj":
   r=adjectives[concept];surfaces=r[1:5] if l=="es" else r[5:9]
   for j,surface in enumerate(surfaces):
    n="sg" if j<2 else "pl";g="m" if j%2==0 else "f"
    attested=surface in nom_forms[l].get((lemma.casefold(),pos,g,n),set())
    brazil=l=="pt-BR" and surface in pt_nom.get((lemma.casefold(),pos,g,n),set())
    add(l,i,pos,"-",n,g,"-",surface,"PortiLexicon-UD" if brazil else "UniMorph" if attested else "authored_adjective_form")
 # Closed-class grammatical vocabulary is original, explicit and small.
 closed=[]
 def grammar(l,id,pos,p,n,g,surface):
  add(l,id,pos,p,n,g,"-",surface,"authored_closed_class")
 for l,pron,det,indef,neg,adv,cl,preps,conj in (
 ("es",[("i","1","sg","-","yo"),("you","2","sg","-","tú"),("he","3","sg","m","él"),("she","3","sg","f","ella"),("we","1","pl","-","nosotros"),("they_m","3","pl","m","ellos"),("they_f","3","pl","f","ellas"),("you_pl","3","pl","-","ustedes")],["el","la","los","las"],["un","una","unos","unas"],"no",["ayer","hoy","mañana","ahora"],["me","nos"],["de","en","a","al","del","por"],["porque","y"]),
 ("pt-BR",[("i","1","sg","-","eu"),("you","3","sg","-","você"),("he","3","sg","m","ele"),("she","3","sg","f","ela"),("we","1","pl","-","nós"),("they_m","3","pl","m","eles"),("they_f","3","pl","f","elas"),("you_pl","3","pl","-","vocês")],["o","a","os","as"],["um","uma","uns","umas"],"não",["ontem","hoje","amanhã","agora"],["me","nos"],["de","em","a","ao","do","por"],["porque","e"])):
  for i,p,n,g,surface in pron:grammar(l,i,"pron",p,n,g,surface)
  # Oblique first-person pronoun after prepositions (a mí / a mim).
  grammar(l,"i_oblique","pron","1","sg","-","mí" if l=="es" else "mim")
  # Authored closed-class equivalences. Grammatical negative concord:
  # RAE DPD, negación/doble negación; Ciberdúvidas 10307 and 36676.
  # No lexical gender is assigned to indefinite quantified referents.
  indefinite=(("indef_someone","alguien","alguém"),("indef_nobody","nadie","ninguém"),
      ("indef_something","algo","algo"),("indef_nothing","nada","nada"),("indef_everything","todo","tudo"))
  for ident,es,pt in indefinite:
   grammar(l,ident,"pron","3","sg","-",es if l=="es" else pt)
  # Invariant neuter demonstratives denote a thing, proposition or
  # discourse reference; masculine singular is predicate agreement,
  # not a claim about the referent's gender. RAE Nueva gramática (2009),
  # FUNAG Manual de Revisão, Pronomes demonstrativos.
  for ident,es,pt in (("deictic_proximal","esto","isto"),("deictic_medial","eso","isso"),("deictic_distal","aquello","aquilo")):
   grammar(l,ident,"pron","3","sg","m",es if l=="es" else pt)
  # Gendered demonstrative pronouns inflect like their determiners
  # (ese/esta/esse) and can head subjects (ese es mi auto).
  for ident,surfaces in (("dem_proximal",("este","esta","estos","estas") if l=="es" else ("este","esta","estes","estas")),
                         ("dem_medial",("ese","esa","esos","esas") if l=="es" else ("esse","essa","esses","essas")),
                         ("dem_distal",("aquel","aquella","aquellos","aquellas") if l=="es" else ("aquele","aquela","aqueles","aquelas"))):
   for j,surface in enumerate(surfaces):
    grammar(l,ident,"pron","3","sg" if j<2 else "pl","m" if j%2==0 else "f",surface)
  for j in range(4):
   n="sg" if j<2 else "pl";g="m" if j%2==0 else "f"
   grammar(l,"def","det","-",n,g,det[j]);grammar(l,"indef","det","-",n,g,indef[j])
  # First-person possessor is explicit. Ambiguous su/seu is not admitted.
  # Gender/number are those of the possessed noun, not the possessor.
  possessives=(("poss_i",("mi","mi","mis","mis") if l=="es" else ("meu","minha","meus","minhas")),
               ("poss_we",("nuestro","nuestra","nuestros","nuestras") if l=="es" else ("nosso","nossa","nossos","nossas")))
  demonstratives=(("proximal",("este","esta","estos","estas") if l=="es" else ("este","esta","estes","estas")),
                  ("medial",("ese","esa","esos","esas") if l=="es" else ("esse","essa","esses","essas")),
                  ("distal",("aquel","aquella","aquellos","aquellas") if l=="es" else ("aquele","aquela","aqueles","aquelas")))
  for ident,surfaces in possessives+demonstratives:
   for j,surface in enumerate(surfaces):grammar(l,ident,"det","-","sg" if j<2 else "pl","m" if j%2==0 else "f",surface)
  # Orthographic Agreement, Base XVIII; explicit preposition/demonstrative
  # combination. Keep semantic distance and noun agreement separate.
  if l=="pt-BR":
   for ident,surfaces in demonstratives:
    for suffix,surface in zip(("m","f","mp","fp"),surfaces):
     for prep,realized in (("de","d"+surface),("in","n"+surface)):
      grammar(l,prep+"_"+ident+"_"+suffix,"prep","-","-","-",realized)
     if ident=="distal":grammar(l,"to_"+ident+"_"+suffix,"prep","-","-","-","à"+surface[1:])
  quantifiers=(("many",("muchos","muchas")),("few",("pocos","pocas")),("several",("varios","varias")),("some",("algunos","algunas"))) if l=="es" else (("many",("muitos","muitas")),("few",("poucos","poucas")),("several",("vários","várias")),("some",("alguns","algumas")))
  for ident,surfaces in quantifiers:
   for g,surface in zip(("m","f"),surfaces):grammar(l,ident,"det","-","pl",g,surface)
  for g in ("m","f"):grammar(l,"each","det","-","sg",g,"cada")
  for g,surface in (("m","poco"),("f","poca")) if l=="es" else (("m","pouco"),("f","pouca")):grammar(l,"little_amount","det","-","sg",g,surface)
  for g,surface in (("m","un poco"),("f","una poca")) if l=="es" else (("m","um pouco"),("f","uma pouca")):grammar(l,"little_amount","det","-","sg",g,surface)
  # Universal definite plural, distributive singular and negative
  # indefinite are distinct quantifier operators, not synonyms.
  universal=(("all_def","pl","m","todos los"),("all_def","pl","f","todas las"),("every","sg","m","todo"),("every","sg","f","toda"),("negative_indef","sg","m","ningún"),("negative_indef","sg","f","ninguna")) if l=="es" else (("all_def","pl","m","todos os"),("all_def","pl","f","todas as"),("every","sg","m","todo"),("every","sg","f","toda"),("negative_indef","sg","m","nenhum"),("negative_indef","sg","f","nenhuma"))
  for ident,n,g,surface in universal:grammar(l,ident,"det","-",n,g,surface)
  # Attributive other and additive/subtractive quantity do not encode
  # an inferred comparison standard or a resolved possessive referent.
  for number in ("sg","pl"):
   for gender in ("m","f"):
    other=("otr" if l=="es" else "outr")+("a" if gender=="f" else "o")+("s" if number=="pl" else "")
    grammar(l,"other","det","-",number,gender,other)
    grammar(l,"quantity_more","det","-",number,gender,"más" if l=="es" else "mais")
    grammar(l,"quantity_less","det","-",number,gender,"menos")
  # Authored, compositional cardinal spelling; value and gender are
  # explicit. Arabic-digit cardinal input keeps its existing path.
  for value in range(2,100):
   for gender in ("m","f"):
    add(l,"number_"+str(value),"det","-","pl",gender,"-",cardinal_words(l,value,gender),"authored_cardinal_composition")
  # Closed numeral components; no enumerated sentence or 10,000-entry
  # vocabulary. The runtime composes a typed integer and checks agreement.
  for ident,surface in (("num_exact_100","cien" if l=="es" else "cem"),
                        ("num_prefix_100","ciento" if l=="es" else "cento"),("num_thousand","mil")):
   for gender in ("m","f"):
    add(l,ident,"det","-","pl",gender,"-",surface,"authored_cardinal_composition")
  hundreds=("doscientos trescientos cuatrocientos quinientos seiscientos setecientos ochocientos novecientos" if l=="es" else "duzentos trezentos quatrocentos quinhentos seiscentos setecentos oitocentos novecentos").split()
  for h,masculine in enumerate(hundreds,2):
   for gender,surface in (("m",masculine),("f",masculine[:-2]+"as")):
    add(l,"num_hundred_"+str(h*100),"det","-","pl",gender,"-",surface,"authored_cardinal_composition")
  grammar(l,"not","neg","-","-","-",neg)
  # Closed ordinal/evaluative prenominal roles. These are grammatical
  # operator identities, not free postnominal adjective mappings.
  # Spanish primer/tercer/gran are the explicit apocopated forms.
  es_ord=("primer","segundo","tercer","cuarto","quinto","sexto","séptimo","octavo","noveno","décimo","último")
  pt_ord=("primeiro","segundo","terceiro","quarto","quinto","sexto","sétimo","oitavo","nono","décimo","último")
  for k,(es,pt) in enumerate(zip(es_ord,pt_ord)):
   ident="ordinal_"+str(k+1) if k<10 else "ordinal_last"
   for g in ("m","f"):
    for n in ("sg","pl"):
     if l=="es" and k in (0,2):
      stem="primer" if k==0 else "tercer"
      surface=stem if g=="m" and n=="sg" else stem+("a" if g=="f" else "o")+("s" if n=="pl" else "")
     else:
      base=es if l=="es" else pt
      surface=base[:-1]+("a" if g=="f" else "o")+("s" if n=="pl" else "")
     add(l,ident,"adj","-",n,g,"-",surface,"authored_prenominal_ordinal_paradigm")
  for g in ("m","f"):
   for n in ("sg","pl"):
    surface="gran" if l=="es" and n=="sg" else "grande" if n=="sg" else "grandes"
    add(l,"pre_great","adj","-",n,g,"-",surface,"authored_prenominal_great_apocope")
    surface=("mism" if l=="es" else "mesm")+("a" if g=="f" else "o")+("s" if n=="pl" else "")
    add(l,"pre_same","adj","-",n,g,"-",surface,"authored_prenominal_coreference_operator")
  # Closed-class degree operators: no comparative or indefinite-quantity
  # inference. These are only licensed in an adjectival constituent.
  for ident,surface in (("degree_very","muy"),("degree_very","mucho"),("degree_very","más"),("degree_too","demasiado"),("degree_little","poco")) if l=="es" else (("degree_very","muito"),("degree_very","mais"),("degree_too","demasiado"),("degree_little","pouco")):
   grammar(l,ident,"adv","-","-","-",surface)
  # Impersonal existential haber/haver: explicit grammatical paradigm,
  # separate from possessive ter and perfect auxiliaries. These are
  # authored standard forms, not claimed as imported corpus rows.
  for tense,surface in zip(("present","past","imperfect","future","conditional"),("hay","hubo","había","habrá","habría") if l=="es" else ("há","houve","havia","haverá","haveria")):
   add(l,"existential","aux","3","sg","-",tense,surface,"authored_impersonal_existential_paradigm")
  # Content-question adverbs: distinct from ordinary adverbial modifiers.
  for key,surface in (("where","dónde"),("when","cuándo"),("why","por qué"),("how","cómo"),("when_at","a qué hora"),("what_object","qué")) if l=="es" else (("where","onde"),("when","quando"),("why","por que"),("how","como"),("when_at","a que horas"),("what_object","o que")):
   grammar(l,key,"wh","-","-","-",surface)
  for i,v in zip(("yesterday","today","tomorrow","now"),adv):grammar(l,i,"adv","-","-","-",v)
  # Explicit frequency semantics. Single canonical surface per language;
  # no probabilistic lexical choice or synonym ranking.
  frequencies=(("always","siempre"),("never","nunca"),("sometimes","a veces"),("often","a menudo"),("rarely","raramente")) if l=="es" else (("always","sempre"),("never","nunca"),("sometimes","às vezes"),("often","frequentemente"),("rarely","raramente"))
  for ident,surface in frequencies:grammar(l,ident,"adv","-","-","-",surface)
  for ident,es,pt in (("phase_already","ya","já"),("phase_still","todavía","ainda"),("additive_also","también","também")):
   add(l,ident,"adv","-","-","-","-",es if l=="es" else pt,"authored_preverbal_clause_operator")
   if l=="es":
    ss=wn_data["es"].get((es,"r"),set());ts=wn_data["pt-BR"].get((pt,"r"),set())
    evidence.append({"source_language":"es","source_id":ident,"target_id":ident,
      "source_lemma":es,"target_lemma":pt,"source_documented_synsets":sorted(ss),
      "target_documented_synsets":sorted(ts),"shared_synsets":sorted(ss&ts),
      "curated_context":"preverbal aspectual/additive operator, scope and polarity constrained; UNREVIEWED"})
  # Authored lexical adjunct inventory. These uninflected meanings are
  # admitted only with the corresponding typed predicate/scope contract.
  # Record independent dictionary evidence when available; no guessed
  # derivation or unrestricted adverb substitution.
  adjuncts=(("manner_well","bien","bem"),("manner_badly","mal","mal"),
    ("manner_slowly","lentamente","lentamente"),("manner_quickly","rápidamente","rapidamente"),
    ("manner_carefully","cuidadosamente","cuidadosamente"),("manner_calmly","tranquilamente","tranquilamente"),
    ("place_here","aquí","aqui"),("place_there","allí","ali"),
    ("time_early","temprano","cedo"),("time_late","tarde","tarde"),
    ("time_recently","recientemente","recentemente"))
  for ident,es,pt in adjuncts:
   surface=es if l=="es" else pt
   add(l,ident,"adv","-","-","-","-",surface,"authored_typed_adjunct")
   if l=="es":
    ss=wn_data["es"].get((es,"r"),set());ts=wn_data["pt-BR"].get((pt,"r"),set())
    evidence.append({"source_language":"es","source_id":ident,"target_id":ident,
      "source_lemma":es,"target_lemma":pt,"source_documented_synsets":sorted(ss),
      "target_documented_synsets":sorted(ts),"shared_synsets":sorted(ss&ts),
      "curated_context":"authored typed manner, time or deictic adjunct; independently recorded WordNet evidence where available; UNREVIEWED"})
  for i,v in zip(("me","us"),cl):grammar(l,i,"clitic","-","-","-",v)
  grammar(l,"refl_3","clitic","-","-","-","se")
  if l=="es":grammar(l,"refl_2","clitic","-","-","-","te")
  grammar(l,"object_you","clitic","-","-","-","te")
  # Authored accusative morphology; no antecedent is inferred from
  # the surface. Source gender/number must match a typed local object.
  # RAE/ASALE NGLE, Sustitutos pronominales del complemento directo:
  # https://temporalweb.asale.org/gramática/sintaxis/sustitutos-pronominales-del-complemento-directo
  # BR written accusative forms: https://www.portugues.com.br/gramatica/pronomes-obliquos-atonos.html
  for ident,es,pt in (("acc3_m_sg","lo","o"),("acc3_f_sg","la","a"),("acc3_m_pl","los","os"),("acc3_f_pl","las","as")):
   grammar(l,ident,"clitic","-","-","-",es if l=="es" else pt)
  for i,v in zip(("de","in","to","to_m","de_m","per_frequency"),preps):grammar(l,i,"prep","-","-","-",v)
  owners=("de él","de ella","de ellos","de ellas") if l=="es" else ("dele","dela","deles","delas")
  for owner,surface in zip(("possessor_he","possessor_she","possessor_they_m","possessor_they_f"),owners):
   grammar(l,owner,"prep","-","-","-",surface)
  for i,v in zip(("because","and"),conj):grammar(l,i,"conj","-","-","-",v)
  for ident,es,pt in (("cause_since","ya que","já que"),("cause_given","dado que","dado que"),
                       ("concession_nonasserted","aunque","ainda que")):
   assert linkage_witnesses[es,pt]
   add(l,ident,"conj","-","-","-","-",es if l=="es" else pt,"Apertium_attested_fixed_linkage")
  grammar(l,"or","conj","-","-","-","o" if l=="es" else "ou")
  if l=="es":grammar(l,"or_u","conj","-","-","-","u")
  grammar(l,"during","prep","-","-","-","durante")
  # Temporal landmarks retain their ordering and explicit de government:
  # https://www.rae.es/dpd/antes ; https://www.rae.es/dpd/después
  # Portuguese antes/depois de, após and desde are literal temporal
  # relational markers, not context-free adverb substitutions.
  grammar(l,"like_as","prep","-","-","-","como")
  grammar(l,"before_marker","prep","-","-","-","antes")
  grammar(l,"after_marker","prep","-","-","-","después" if l=="es" else "depois")
  grammar(l,"time_later","adv","-","-","-","después" if l=="es" else "depois")
  grammar(l,"time_soon","adv","-","-","-","pronto" if l=="es" else "logo")
  grammar(l,"since_marker","prep","-","-","-","desde")
  # Spatial relations preserve the figure/ground distinction. Compound
  # markers are lexical units with explicit de government; the runtime
  # supplies the contracted article from target gender and number.
  spatial=(("spatial_near","cerca","perto"),("spatial_far","lejos","longe"),
           ("spatial_inside","dentro","dentro"),("spatial_outside","fuera","fora"),
           ("spatial_below","debajo","embaixo"),("spatial_above","encima","em cima"),
           ("spatial_behind","detrás","atrás"),("spatial_front","delante","diante"),
           ("spatial_between","entre","entre"),("spatial_over","sobre","sobre"))
  for ident,es,pt in spatial:grammar(l,ident,"prep","-","-","-",es if l=="es" else pt)
  if l=="pt-BR":grammar(l,"after_simple","prep","-","-","-","após")
  # Clause complementizer: matrix valency is a distinct vcl frame.
  grammar(l,"that","conj","-","-","-","que")
  grammar(l,"but","conj","-","-","-","pero" if l=="es" else "mas")
  for ident,surface in (("when_temporal","cuando" if l=="es" else "quando"),("while_temporal","mientras" if l=="es" else "enquanto"),("if_condition","si" if l=="es" else "se")):grammar(l,ident,"conj","-","-","-",surface)
  grammar(l,"with","prep","-","-","-","con" if l=="es" else "com")
  grammar(l,"about","prep","-","-","-","sobre")
  grammar(l,"agent","prep","-","-","-","por")
  if l=="pt-BR":
   for ident,surface in (("agent_m","pelo"),("agent_f","pela"),("agent_mp","pelos"),("agent_fp","pelas")):
    grammar(l,ident,"prep","-","-","-",surface)
  if l=="pt-BR":grammar(l,"destination","prep","-","-","-","para")
  grammar(l,"purpose","prep","-","-","-","para")
  # Contraction tokens are a distinct preposition+definite article category.
  if l=="pt-BR":
   for i,v in (("de_f","da"),("de_mp","dos"),("de_fp","das"),("in_m","no"),("in_f","na"),("in_mp","nos"),("in_fp","nas"),("to_f","à"),("to_mp","aos"),("to_fp","às")):grammar(l,i,"prep","-","-","-",v)
 # Validate every accepted directional mapping against actual nonempty forms.
 available={(r[0],r[1],r[2]) for r in formset}
 kept=[]
 for sl,src,tl,tgt,sp,tp,objects in accepted:
  if (sl,src,sp) in available and (tl,tgt,tp) in available:kept.append((sl,src,tl,tgt,sp,tp,objects))
  else:rejected.append({"source_language":sl,"source_id":src,"target_id":tgt,"reason":"missing_paradigm"})
 # Filter frames to source nouns with mappings, but do not change the evaluation corpus.
 ids={(l,i) for l,i,*_ in kept}
 adjusted=[]
 for sl,src,tl,tgt,sp,tp,objects in kept:
  prefix="es_" if sl=="es" else "pt_"
  if objects!="-":
   objects=",".join(sorted(x for x in objects.split(",") if (sl,prefix+x) in ids))
   if not objects:rejected.append({"source_language":sl,"source_id":src,"reason":"no_mapped_arguments"});continue
  adjusted.append((sl,src,tl,tgt,sp,tp,objects))
 kept=adjusted
 # Multiword finite construction derived from attested finite forms of
 # volver/voltar and the separately validated read mapping. Original
 # authored structural rule, not a source-attested idiom dictionary.
 for sl,tl,prefix,tprefix,suffix in (("es","pt-BR","es_","pt_","a leer"),("pt-BR","es","pt_","es_","a ler")):
  old=next((r for r in kept if r[0]==sl and r[1]==prefix+"read"),None)
  ret=next((r for r in kept if r[0]==sl and r[1]==prefix+"return"),None)
  if not old or not ret:continue
  for row in sorted(formset):
   if row[0]==sl and row[1]==prefix+"return" and row[2]=="vi" and row[6] not in ("gerund","infinitive"):
    add(sl,prefix+"reread","vt",row[3],row[4],row[5],row[6],row[7]+" "+suffix,"authored_multiword_from_UniMorph")
  kept.append((sl,prefix+"reread",tl,tprefix+"reread","vt","vt",old[6]))
  evidence.append({"source_language":sl,"source_id":prefix+"reread","target_id":tprefix+"reread","curated_context":"explicit volver/voltar a + read infinitive construction; derived from attested finite return forms","shared_synsets":[]})
 # Fail closed if one direction lacks its generated target forms.
 avail={(r[0],r[1],r[2]) for r in formset}
 kept=[r for r in kept if (r[0],r[1],r[4]) in avail and (r[2],r[3],r[5]) in avail]
 # Compositional modality: lexical infinitive is the attested WordNet
 # lemma, not a guessed stem. In these languages the uninflected
 # dictionary verb headword is the infinitive. No extra lexical sense
 # is invented. Only mapped, finite-paradigm-bearing verbs are admitted.
 # Auxiliaries use independently loaded, attested finite morphology.
 modal_counts=collections.Counter()
 for l in ("es","pt-BR"):
  for sense,lemma in (("prospective","ir"),("desire","querer"),("ability","poder"),("progressive","estar")):
   for (lem,p,n,t),surfaces in sorted(verb_forms[l].items()):
    if lem!=lemma or t in ("gerund","infinitive","subj_future"):continue
    if sense=="progressive" and t not in ("present","imperfect","past","future"):continue
    if sense=="prospective" and t not in ("present","imperfect"):continue
    for surface in sorted(surfaces):
     # Spanish ir a versus Brazilian Portuguese ir + infinitive.
     if sense=="prospective" and l=="es":surface+=" a"
     add(l,sense,"aux",p,n,"-",t,surface,"authored_irregular_auxiliary_paradigm" if l=="es" and (lem,p,n,t) in derived_aux_cells else "authored_auxiliary_construction_from_UniMorph_historical" if l=="es" and (lem,p,n,t) in historical_cells else "authored_auxiliary_construction_from_PortiLexicon" if l=="pt-BR" else "authored_auxiliary_construction_from_UniMorph")
     modal_counts[l+"/"+sense]+=1
 for lang,entries in extended_aux.items():
  for sense,lemma,suffix in entries:
   allowed={"present","imperfect"} if sense=="recent" else {"present","past","imperfect","future","conditional"}
   for (lex,p,n,t),surfaces in sorted(verb_forms[lang].items()):
    if lex!=lemma or t not in allowed:continue
    if lang=="pt-BR":source="PortiLexicon-UD"
    elif (lex,p,n,t) in historical_cells:source="UniMorph_historical"
    else:source="UniMorph"
    for surface in sorted(surfaces):
     add(lang,sense,"aux",p,n,"-",t,surface+suffix,"authored_auxiliary_construction_from_"+source)
     modal_counts[lang+"/"+sense]+=1
 for sl,src,tl,tgt,sp,tp,_ in kept:
  for l,i,pos in ((sl,src,sp),(tl,tgt,tp)):
   if not pos.startswith("v") or (l,i) not in specs:continue
   lemma=specs[l,i][0]
   # A dictionary headword can have a stressed hiatus (oír, reír) or
   # the irregular Portuguese ending of pôr and its prefixed forms.
   endings=("ar","er","ir","ír") if l=="es" else ("ar","er","ir","por","pôr")
   if not lemma.isalpha() or lemma=="por" or not lemma.endswith(endings):continue
   add(l,i,pos,"-","-","-","infinitive",lemma,"WordNet_attested_infinitive_lemma")
 morph_stats["compositional_auxiliary_forms"]=dict(modal_counts)
 # Spanish noun paradigm evidence: supplement missing cells from the
 # pinned historical source. For a singular citation lemma with one
 # uniquely attested gender and plural, permit the literal citation
 # headword (never invent a plural). Keep the origin for every row.
 # Apply to the independently sourced inventory, not the frozen corpus.
 noun_origins={}
 noun_cells=collections.defaultdict(dict)
 for (lemma,pos,g,n),surfaces in nom_forms["es"].items():
  if pos=="noun":noun_cells[lemma][g,n]=surfaces
 for (lemma,pos,g,n),surfaces in historical_nom.items():
  if pos=="noun" and (g,n) not in noun_cells[lemma]:
   noun_cells[lemma][g,n]=surfaces
   noun_origins[lemma,g,n]="UniMorph_historical_noun"
 citation_count=0
 for lemma,cells in sorted(noun_cells.items()):
  genders={g for g,n in cells}
  if not lemma.isalpha() or len(genders)!=1 or not wn_data["es"].get((lemma,"n")):continue
  g=next(iter(genders))
  if (g,"sg") not in cells and len(cells.get((g,"pl"),set()))==1 and lemma not in cells[(g,"pl")]:
   cells[g,"sg"]={lemma}
   noun_origins[lemma,g,"sg"]="UniMorph_citation_headword_noun"
   citation_count+=1
 for lemma,cells in noun_cells.items():
  for (g,n),surfaces in cells.items():nom_forms["es"][lemma,"noun",g,n]=surfaces
 morph_stats["es_noun_missing_cells"]={"historical_cells":sum(x=="UniMorph_historical_noun" for x in noun_origins.values()),"citation_headwords":citation_count}
 def noun_origin(l,lemma,g,n,default):
  return noun_origins.get((lemma,g,n),default) if l=="es" else default
 # Automatic *noun* transfer candidates: a lemma must have one documented
 # WordNet noun synset, exactly one gender, one attested singular and plural,
 # and exactly one eligible target lemma. Do not prefer target by frequency.
 # Curated lemmas are excluded on both sides; no transitive frame is widened.
 # These are research candidates, not human-verified sense equivalences.
 auto_candidates={}
 auto_by_syn={}
 for l,source_forms in (("es",nom_forms["es"]),("pt-BR",pt_nom)):
  curated={lemma.casefold() for (lang,_),(lemma,pos) in specs.items() if lang==l and pos=="noun"}
  by_lemma=collections.defaultdict(dict)
  for (lemma,pos,g,n),surfaces in source_forms.items():
   if pos=="noun":by_lemma[lemma][g,n]=surfaces
  auto_candidates[l]={};auto_by_syn[l]=collections.defaultdict(list)
  for lemma,cells in sorted(by_lemma.items()):
   if lemma in curated or not lemma.isalpha():continue
   synsets=wn_data[l].get((lemma,"n"),set())
   if len(synsets)!=1:continue
   genders={g for g,n in cells}
   if len(genders)!=1:continue
   g=next(iter(genders));sing=cells.get((g,"sg"),set());plur=cells.get((g,"pl"),set())
   if sing!={lemma} or len(plur)!=1:continue
   syn=next(iter(synsets));key=("es_" if l=="es" else "pt_")+"wn_"+syn[:-2]+"_"+digest(lemma.encode())[:12]
   auto_candidates[l][lemma]=(key,syn,g,lemma,next(iter(plur)))
   auto_by_syn[l][syn].append(lemma)
 auto_counts=collections.Counter()
 for sl,tl in (("es","pt-BR"),("pt-BR","es")):
  for lemma,(src,syn,sg,ss,sp) in sorted(auto_candidates[sl].items()):
   targets=auto_by_syn[tl].get(syn,[])
   if len(targets)!=1:continue
   tgt,_,tg,ts,tp=auto_candidates[tl][targets[0]]
   add(sl,src,"noun","-","sg",sg,"-",ss,noun_origin(sl,lemma,sg,"sg","UniMorph_auto_noun" if sl=="es" else "PortiLexicon_auto_noun"))
   add(sl,src,"noun","-","pl",sg,"-",sp,noun_origin(sl,lemma,sg,"pl","UniMorph_auto_noun" if sl=="es" else "PortiLexicon_auto_noun"))
   add(tl,tgt,"noun","-","sg",tg,"-",ts,noun_origin(tl,targets[0],tg,"sg","UniMorph_auto_noun" if tl=="es" else "PortiLexicon_auto_noun"))
   add(tl,tgt,"noun","-","pl",tg,"-",tp,noun_origin(tl,targets[0],tg,"pl","UniMorph_auto_noun" if tl=="es" else "PortiLexicon_auto_noun"))
   kept.append((sl,src,tl,tgt,"noun","noun","-"))
   evidence.append({"source_language":sl,"source_id":src,"target_id":tgt,"source_lemma":lemma,"target_lemma":targets[0],"shared_synsets":[syn],"curated_context":"automatic conservative monosemous noun alignment, complete attested gender/number cells; UNREVIEWED"})
   auto_counts[sl]+=1
 morph_stats["auto_monosemous_noun_alignment"]={"eligible_es":len(auto_candidates["es"]),"eligible_pt":len(auto_candidates["pt-BR"]),"directional_maps":dict(auto_counts)}
 # Equal-sense-set nominal expansion: admit multi-sense nouns only if
 # every documented source AND target sense is identical and belongs to
 # one shared nonhuman physical class. No intersection-only matching,
 # frequency ranking or narrowing; require complete unique noun cells.
 poly_by_set={};poly_cells={}
 for l,source_forms in (("es",nom_forms["es"]),("pt-BR",pt_nom)):
  curated={lemma.casefold() for (lang,_),(lemma,pos) in specs.items() if lang==l and pos=="noun"}
  by_lemma=collections.defaultdict(dict)
  for (lemma,pos,g,n),surfaces in source_forms.items():
   if pos=="noun":by_lemma[lemma][g,n]=surfaces
  poly_by_set[l]=collections.defaultdict(list);poly_cells[l]={}
  for lemma,cells in sorted(by_lemma.items()):
   if lemma in curated or not lemma.isalpha():continue
   synsets=wn_data[l].get((lemma,"n"),set())
   if len(synsets)<2:continue
   classes={noun_classes.get(syn) for syn in synsets}
   if len(classes)!=1 or not classes<={"artifact","food","plant","animal","object","location","body"}:continue
   genders={g for g,n in cells}
   if len(genders)!=1:continue
   g=next(iter(genders));sing=cells.get((g,"sg"),set());plur=cells.get((g,"pl"),set())
   if sing!={lemma} or len(plur)!=1:continue
   senses=tuple(sorted(synsets));poly_cells[l][lemma]=(senses,g,next(iter(plur)));poly_by_set[l][senses].append(lemma)
 poly_counts=collections.Counter()
 def poly_id(l,lemma,senses):
  return ("es_" if l=="es" else "pt_")+"wnp_"+digest(("|".join(senses)+"|"+lemma).encode())[:20]
 for sl,tl in (("es","pt-BR"),("pt-BR","es")):
  for lemma,(senses,g,plural) in sorted(poly_cells[sl].items()):
   targets=poly_by_set[tl].get(senses,[])
   if len(targets)!=1:continue
   target=targets[0];src=poly_id(sl,lemma,senses);tgt=poly_id(tl,target,senses)
   for lang,ident,lex in ((sl,src,lemma),(tl,tgt,target)):
    _,gender,pl=poly_cells[lang][lex]
    origin="UniMorph_equal_sense_set_noun" if lang=="es" else "PortiLexicon_equal_sense_set_noun"
    add(lang,ident,"noun","-","sg",gender,"-",lex,noun_origin(lang,lex,gender,"sg",origin));add(lang,ident,"noun","-","pl",gender,"-",pl,noun_origin(lang,lex,gender,"pl",origin))
   kept.append((sl,src,tl,tgt,"noun","noun","-"))
   evidence.append({"source_language":sl,"source_id":src,"target_id":tgt,"source_lemma":lemma,"target_lemma":target,"shared_synsets":list(senses),"curated_context":"exact equal documented sense sets with one nonhuman semantic class and attested unique paradigm; UNREVIEWED"})
   poly_counts[sl]+=1
 morph_stats["equal_sense_set_noun_alignment"]={"eligible":{l:len(v) for l,v in poly_cells.items()},"directional_maps":dict(poly_counts)}
 # Directional sense-cover transfer for nouns. A target must cover every
 # documented source sense (not merely intersect it), and all documented
 # source and target senses must have the same Princeton lexical file.
 # This preserves lexical ambiguity where the destination word supports
 # it, without ranking senses, inventing equivalences, or inferring reverse
 # transfer. Exclude people/groups and unknown lexical files. No new
 # verb argument class is inferred for abstract lexical files.
 with zipfile.ZipFile(a.cache/"princeton-wn30") as z:
  lexfiles={parts[0]+"-n":int(parts[1]) for line in z.read("wordnet/data.noun").decode("ascii").splitlines()
    if line and line[0].isdigit() for parts in [line.split("|",1)[0].split()]}
 covered_cells={};covered_index={}
 allowed_lexfiles=set(range(3,29))-{14,18}
 for l,source_forms in (("es",nom_forms["es"]),("pt-BR",pt_nom)):
  curated={lemma.casefold() for (lang,_),(lemma,pos) in specs.items() if lang==l and pos=="noun"}
  by_lemma=collections.defaultdict(dict)
  for (lemma,pos,g,n),surfaces in source_forms.items():
   if pos=="noun":by_lemma[lemma][g,n]=surfaces
  covered_cells[l]={};covered_index[l]=collections.defaultdict(set)
  for lemma,cells in sorted(by_lemma.items()):
   if lemma in curated or not lemma.isalpha():continue
   senses=frozenset(wn_data[l].get((lemma,"n"),set()))
   files={lexfiles.get(s) for s in senses}
   if not senses or not files<=allowed_lexfiles:continue
   # Multi-domain nouns can be equivalent as whole lexical items. Keep
   # every documented reading; do not project them onto a single class.
   # Require exact sense-set identity for the multi-domain extension.
   file_signature=tuple(sorted(files)) if len(files)>1 else next(iter(files))
   genders={g for g,n in cells}
   if len(genders)!=1:continue
   gender=next(iter(genders));sing=cells.get((gender,"sg"),set());plur=cells.get((gender,"pl"),set())
   if sing!={lemma} or len(plur)!=1:continue
   # Reuse previous noun IDs, so an existing target does not acquire a
   # second lexical reading merely because another source maps to it.
   if len(senses)==1:
    key=("es_" if l=="es" else "pt_")+"wn_"+next(iter(senses))[:-2]+"_"+digest(lemma.encode())[:12]
   else:key=poly_id(l,lemma,tuple(sorted(senses)))
   covered_cells[l][lemma]=(key,senses,gender,next(iter(plur)),file_signature)
   for syn in senses:covered_index[l][syn].add(lemma)
 def covering_targets(source,index,cells,lexfile):
  if not source:return []
  matches=set.intersection(*(set(index.get(syn,set())) for syn in sorted(source)))
  return sorted(t for t in matches if cells[t][4]==lexfile and
    (source==cells[t][1] if isinstance(lexfile,tuple) else source<=cells[t][1]))
 # Corpus-independent selector assertions: exact and wider targets,
 # ambiguity and partial-overlap rejection.
 fixture_cells={"exact":("x",frozenset({"a"}),"m","xs",6),"wide":("y",frozenset({"a","b"}),"m","ys",6),"partial":("z",frozenset({"b","c"}),"m","zs",6)}
 fixture_index={"a":{"exact","wide"},"b":{"wide","partial"},"c":{"partial"}}
 assert covering_targets(frozenset({"a","b"}),fixture_index,fixture_cells,6)==["wide"]
 assert covering_targets(frozenset({"a"}),fixture_index,fixture_cells,6)==["exact","wide"]
 assert not covering_targets(frozenset({"a","c"}),fixture_index,fixture_cells,6)
 assert not covering_targets(frozenset({"a","b"}),fixture_index,fixture_cells,13)
 multi_cells={"exact":("x",frozenset({"a","b"}),"m","xs",(6,10)),"wide":("y",frozenset({"a","b","c"}),"m","ys",(6,10))}
 multi_index={"a":{"exact","wide"},"b":{"exact","wide"},"c":{"wide"}}
 assert covering_targets(frozenset({"a","b"}),multi_index,multi_cells,(6,10))==["exact"]
 assert not covering_targets(frozenset({"a"}),multi_index,multi_cells,(6,10))
 existing={(r[0],r[1]) for r in kept};cover_counts=collections.Counter();cover_rejected=collections.Counter();direct_corroborated=collections.Counter()
 for sl,tl in (("es","pt-BR"),("pt-BR","es")):
  for lemma,(src,senses,gender,plural,lexfile) in sorted(covered_cells[sl].items()):
   if (sl,src) in existing:continue
   targets=covering_targets(senses,covered_index[tl],covered_cells[tl],lexfile)
   direct_record=corroboration(sl,lemma,"n")
   target,corroborated=corroborated_target(targets,direct_record)
   if target is None:
    cover_rejected[sl+("/no_cover" if not targets else "/multiple_covers")]+=1
    continue
   tgt,target_senses,tg,tp,_=covered_cells[tl][target]
   for lang,ident,lex,g,pl in ((sl,src,lemma,gender,plural),(tl,tgt,target,tg,tp)):
    origin="UniMorph_directional_sense_cover_noun" if lang=="es" else "PortiLexicon_directional_sense_cover_noun"
    add(lang,ident,"noun","-","sg",g,"-",lex,noun_origin(lang,lex,g,"sg",origin));add(lang,ident,"noun","-","pl",g,"-",pl,noun_origin(lang,lex,g,"pl",origin))
   kept.append((sl,src,tl,tgt,"noun","noun","-"));existing.add((sl,src))
   evidence.append({"source_language":sl,"source_id":src,"target_id":tgt,"source_lemma":lemma,"target_lemma":target,"shared_synsets":sorted(senses),"target_documented_synsets":sorted(target_senses),"lexfile":lexfile,"curated_context":"directional target covering every documented source sense; exact equality required for multi-domain nouns; UNREVIEWED"})
   if corroborated:
    evidence[-1]["direct_corroboration"]=direct_record
    direct_corroborated[sl+"/noun"]+=1
   cover_counts[sl]+=1
 morph_stats["directional_sense_cover_nouns"]={"eligible":{l:len(v) for l,v in covered_cells.items()},"directional_maps":dict(cover_counts),"withheld":dict(cover_rejected)}
 # Automatic adjective transfer: require one shared synset, unique target
 # lemma and every gender/number cell explicitly attested. Exclude
 # curated lemmas in both directions. No copular class is inferred.
 adj_by_syn={};adj_cells={};adj_headword_cells=set();adj_poly_cells={};adj_poly_index={}
 for l,source_forms in (("es",nom_forms["es"]),("pt-BR",pt_nom)):
  curated={lemma.casefold() for (lang,_),(lemma,pos) in specs.items() if lang==l and pos=="adj"}
  by_lemma=collections.defaultdict(dict)
  for (lemma,pos,g,n),surfaces in source_forms.items():
   if pos=="adj":by_lemma[lemma][g,n]=surfaces
  if l=="es":
   for (lemma,pos,g,n),surfaces in historical_nom.items():
    if pos=="adj" and (g,n) not in by_lemma[lemma]:by_lemma[lemma][g,n]=surfaces
  adj_by_syn[l]=collections.defaultdict(list);adj_cells[l]={}
  adj_poly_cells[l]={};adj_poly_index[l]=collections.defaultdict(set)
  for lemma,cells in sorted(by_lemma.items()):
   if lemma in curated or not lemma.isalpha():continue
   synsets=wn_data[l].get((lemma,"a"),set())
   if l=="es" and synsets and ("m","sg") not in cells:
    # Spanish UniMorph often omits the uninflected dictionary headword.
    # Accept identity ONLY with all other cells uniquely attested and
    # shared lexical evidence; no guessed endings for missing inflections.
    if all(len(cells.get(k,set()))==1 for k in (("f","sg"),("m","pl"),("f","pl"))):
     cells["m","sg"]={lemma};adj_headword_cells.add((lemma,"m","sg"))
    # Gender-invariant plural: when both plural readings are identical
    # and no singular gender distinction is present, a lexical headword
    # is not enough to prove both singular forms. Require source
    # invariant plural annotation and separately identical target
    # inflection before emitting the inferred singular pair.
    elif ("f","sg") not in cells and len(cells.get(("m","pl"),set()))==1 and cells.get(("m","pl"))==cells.get(("f","pl")):
     # Only use vowel-final invariant -e and transparent -es plural;
     # other gender-invariant classes need a separate attestation.
     if lemma.endswith("e") and cells[("m","pl")]=={lemma+"s"}:
      for g in ("m","f"):cells[g,"sg"]={lemma};adj_headword_cells.add((lemma,g,"sg"))
   if not synsets or any(len(cells.get((g,n),set()))!=1 for g in ("m","f") for n in ("sg","pl")) or cells["m","sg"]!={lemma}:continue
   if len(synsets)>1:
    senses=frozenset(synsets);adj_poly_cells[l][lemma]=(senses,cells);adj_poly_index[l][senses].add(lemma)
    continue
   syn=next(iter(synsets));adj_cells[l][lemma]=(syn,cells);adj_by_syn[l][syn].append(lemma)
 aa_counts=collections.Counter()
 def adj_id(l,lemma,syn):
  return ("es_" if l=="es" else "pt_")+"wna_"+syn[:-2]+"_"+digest(lemma.encode())[:12]
 for sl,tl in (("es","pt-BR"),("pt-BR","es")):
  for lemma,(syn,cells) in sorted(adj_cells[sl].items()):
   targets=adj_by_syn[tl].get(syn,[])
   direct_record=corroboration(sl,lemma,"a")
   target,corroborated=corroborated_target(targets,direct_record)
   if target is None:continue
   src=adj_id(sl,lemma,syn);tgt=adj_id(tl,target,syn)
   for lang,ident,lex in ((sl,src,lemma),(tl,tgt,target)):
    for (g,n),surfaces in sorted(adj_cells[lang][lex][1].items()):
     for surface in sorted(surfaces):
      origin="PortiLexicon_auto_adjective" if lang=="pt-BR" else "UniMorph_citation_headword_adjective" if (lex,g,n) in adj_headword_cells else "UniMorph_auto_adjective" if surface in nom_forms[lang].get((lex,"adj",g,n),set()) else "UniMorph_historical_auto_adjective"
      add(lang,ident,"adj","-",n,g,"-",surface,origin)
   kept.append((sl,src,tl,tgt,"adj","adj","-"))
   evidence.append({"source_language":sl,"source_id":src,"target_id":tgt,"source_lemma":lemma,"target_lemma":target,"shared_synsets":[syn],"curated_context":"automatic one-synset attributive adjective, complete attested agreement; no inferred copular valency; UNREVIEWED"})
   if corroborated:
    evidence[-1]["direct_corroboration"]=direct_record
    direct_corroborated[sl+"/adj"]+=1
   aa_counts[sl]+=1
 morph_stats["auto_adjective_alignment"]={"eligible":{l:len(v) for l,v in adj_cells.items()},"directional_maps":dict(aa_counts),"explicit_headword_identity_cells":len(adj_headword_cells)}
 # Preserve whole adjective ambiguity when all documented senses agree.
 # Exact multi-sense set equality is stricter than sharing one synset.
 # Attributive agreement only: no invented copular or scalar semantics.
 adj_poly_counts=collections.Counter();adj_poly_rejected=collections.Counter()
 for sl,tl in (("es","pt-BR"),("pt-BR","es")):
  for lemma,(senses,cells) in sorted(adj_poly_cells[sl].items()):
   targets=sorted(adj_poly_index[tl].get(senses,set()))
   direct_record=corroboration(sl,lemma,"a")
   target,corroborated=corroborated_target(targets,direct_record)
   if target is None:
    adj_poly_rejected[sl+("/missing_exact_set" if not targets else "/ambiguous_target")]+=1;continue
   def ident(lang,lex):
    return ("es_" if lang=="es" else "pt_")+"wna_set_"+digest((lex+"|"+"|".join(sorted(senses))).encode())[:20]
   src,tgt=ident(sl,lemma),ident(tl,target)
   for lang,identifier,lex in ((sl,src,lemma),(tl,tgt,target)):
    for (g,n),surfaces in sorted(adj_poly_cells[lang][lex][1].items()):
     for surface in sorted(surfaces):
      origin="PortiLexicon_poly_adjective" if lang=="pt-BR" else "UniMorph_citation_headword_adjective" if (lex,g,n) in adj_headword_cells else "UniMorph_poly_adjective" if surface in nom_forms[lang].get((lex,"adj",g,n),set()) else "UniMorph_historical_poly_adjective"
      add(lang,identifier,"adj","-",n,g,"-",surface,origin)
   kept.append((sl,src,tl,tgt,"adj","adj","-"))
   row={"source_language":sl,"source_id":src,"target_id":tgt,"source_lemma":lemma,"target_lemma":target,"shared_synsets":sorted(senses),"target_documented_synsets":sorted(senses),"curated_context":"exact complete multi-sense adjective equivalence, attested agreement, attributive only; UNREVIEWED"}
   if corroborated:row["direct_corroboration"]=direct_record
   evidence.append(row);adj_poly_counts[sl]+=1
 morph_stats["exact_multisense_adjectives"]={"eligible":{l:len(v) for l,v in adj_poly_cells.items()},"maps":dict(adj_poly_counts),"withheld":dict(adj_poly_rejected)}
 # Extend the executable verb inventory using real WordNet frame evidence.
 # Require independent complete present paradigms on both sides and a
 # single eligible target lemma per direction. No transitive frame is
 # inferred from a dictionary equivalence.
 auto_verb_cells={};auto_verb_by_syn={}
 for l in ("es","pt-BR"):
  auto_verb_cells[l]=collections.defaultdict(dict)
  auto_verb_by_syn[l]=collections.defaultdict(list)
  for cell,values in verb_forms[l].items():
   lemma,p,n,t=cell
   if lemma in auto_verb_lemmas[l]:auto_verb_cells[l][lemma][p,n,t]=values
  required={("1","sg","present"),("3","sg","present"),("1","pl","present"),("3","pl","present")}
  if l=="es":required.add(("2","sg","present"))
  for lemma,cells in sorted(auto_verb_cells[l].items()):
   if all(len(cells.get(k,set()))==1 for k in required):
    auto_verb_by_syn[l][auto_verb_lemmas[l][lemma]].append(lemma)
 def verb_id(l,lemma,syn):
  return ("es_" if l=="es" else "pt_")+"framev_"+syn[:-2]+"_"+digest(lemma.encode())[:12]
 av_counts=collections.Counter()
 for sl,tl in (("es","pt-BR"),("pt-BR","es")):
  for syn,lemmas in sorted(auto_verb_by_syn[sl].items()):
   targets=auto_verb_by_syn[tl].get(syn,[])
   if len(targets)!=1:continue
   for lemma in lemmas:
    target=targets[0];src=verb_id(sl,lemma,syn);tgt=verb_id(tl,target,syn)
    for lang,ident,lex in ((sl,src,lemma),(tl,tgt,target)):
     for (p,n,t),values in sorted(auto_verb_cells[lang][lex].items()):
      for surface in sorted(values):
       add(lang,ident,"vi",p,n,"-",t,surface,"PortiLexicon-UD_frame_verb" if lang=="pt-BR" else "UniMorph_historical_frame_verb" if (lex,p,n,t) in historical_cells else "UniMorph_frame_verb")
     add(lang,ident,"vi","-","-","-","infinitive",lex,"WordNet_attested_infinitive_lemma")
    kept.append((sl,src,tl,tgt,"vi","vi","-"))
    evidence.append({"source_language":sl,"source_id":src,"target_id":tgt,"source_lemma":lemma,"target_lemma":target,"shared_synsets":[syn],"generic_english_frames":verb_frames[syn],"curated_context":"conservative intransitive frame alignment; only overt personal-pronoun subjects; cross-language valency and quality UNREVIEWED"})
    av_counts[sl]+=1
 morph_stats["auto_intransitive_alignment"]={"eligible_english_synsets":len(verb_frames),"eligible_source_lemmas":{l:len(v) for l,v in auto_verb_lemmas.items()},"directional_maps":dict(av_counts)}
 # Source-attested transitive candidates: explicit physical object
 # constraints, complete present morphology and unique target. These are
 # restricted to overt personal-pronoun subjects by the runtime. English
 # frames are not an Iberian valency certification; review remains pending.
 at_cells={};at_syn={}
 for l in ("es","pt-BR"):
  at_cells[l]=collections.defaultdict(dict);at_syn[l]=collections.defaultdict(list)
  for (lemma,p,n,t),values in verb_forms[l].items():
   if lemma in auto_transitive_lemmas[l]:at_cells[l][lemma][p,n,t]=values
  required={("1","sg","present"),("3","sg","present"),("1","pl","present"),("3","pl","present")}
  if l=="es":required.add(("2","sg","present"))
  for lemma,cells in sorted(at_cells[l].items()):
   if all(len(cells.get(k,set()))==1 for k in required):at_syn[l][auto_transitive_lemmas[l][lemma]].append(lemma)
 def at_id(l,lemma,syn):
  return ("es_" if l=="es" else "pt_")+"framet_"+syn[:-2]+"_"+digest(lemma.encode())[:12]
 at_counts=collections.Counter();auto_class_policy=[]
 for sl,tl in (("es","pt-BR"),("pt-BR","es")):
  for syn,lemmas in sorted(at_syn[sl].items()):
   targets=at_syn[tl].get(syn,[])
   if len(targets)!=1:continue
   for lemma in lemmas:
    target=targets[0];src=at_id(sl,lemma,syn);tgt=at_id(tl,target,syn)
    lexfile,classes=transitive_frames[syn]
    for lang,ident,lex in ((sl,src,lemma),(tl,tgt,target)):
     for (p,n,t),values in sorted(at_cells[lang][lex].items()):
      for surface in sorted(values):
       add(lang,ident,"vt",p,n,"-",t,surface,"PortiLexicon-UD_frame_verb" if lang=="pt-BR" else "UniMorph_historical_frame_verb" if (lex,p,n,t) in historical_cells else "UniMorph_frame_verb")
     add(lang,ident,"vt","-","-","-","infinitive",lex,"WordNet_attested_infinitive_lemma")
    # Nonmatching sentinel: runtime class gate, never arbitrary object.
    kept.append((sl,src,tl,tgt,"vt","vt","__class_only__"))
    auto_class_policy.append((sl,src,",".join(sorted(classes))))
    evidence.append({"source_language":sl,"source_id":src,"target_id":tgt,"source_lemma":lemma,"target_lemma":target,"shared_synsets":[syn],"generic_english_frames":[8],"verb_lexfile":lexfile,"argument_classes":list(classes),"curated_context":"automatic restricted physical transitive frame; explicit pronoun subject, class-constrained nonhuman object; UNREVIEWED"})
    at_counts[sl]+=1
 morph_stats["auto_physical_transitive_alignment"]={"eligible_english_synsets":len(transitive_frames),"eligible_source_lemmas":{l:len(v) for l,v in auto_transitive_lemmas.items()},"directional_maps":dict(at_counts)}
 # A second alignment pass for source verbs with more than one
 # documented reading, or previously unmapped monosemous verbs.
 # The target must preserve every source sense; a wider target is
 # allowed only if ALL target senses also have the same frame.
 # No candidate with an overlapping but incomplete sense set.
 cv_cells={};cv_index={}
 for l in ("es","pt-BR"):
  cells=collections.defaultdict(dict)
  for (lemma,p,n,t),values in verb_forms[l].items():
   if lemma in covered_verbs[l]:cells[lemma][p,n,t]=values
  required={("1","sg","present"),("3","sg","present"),("1","pl","present"),("3","pl","present")}
  if l=="es":required.add(("2","sg","present"))
  cv_cells[l]={};cv_index[l]=collections.defaultdict(set)
  for lemma,forms in sorted(cells.items()):
   if not all(len(forms.get(k,set()))==1 for k in required):continue
   senses,sig=covered_verbs[l][lemma]
   cv_cells[l][lemma]=(senses,sig,forms)
   for syn in senses:cv_index[l][syn].add(lemma)
 def cv_id(l,lemma,senses,kind):
  if len(senses)==1:
   syn=next(iter(senses))
   return verb_id(l,lemma,syn) if kind=="vi" else at_id(l,lemma,syn)
  return ("es_" if l=="es" else "pt_")+("framev_" if kind=="vi" else "framet_")+"set_"+digest(("|".join(sorted(senses))+"|"+lemma).encode())[:20]
 def cv_targets(senses,sig,index,cells):
  if not senses:return []
  return sorted(t for t in set.intersection(*(set(index.get(s,set())) for s in sorted(senses)))
   if cells[t][1]==sig and senses<=cells[t][0])
 fixture={"full":(frozenset({"a","b"}),("vi",1,()),{}),"partial":(frozenset({"a"}),("vi",1,()),{}),"otherframe":(frozenset({"a","b"}),("vt",1,("food",)),{})}
 fixture_idx={"a":{"full","partial","otherframe"},"b":{"full","otherframe"}}
 assert cv_targets(frozenset({"a","b"}),("vi",1,()),fixture_idx,fixture)==["full"]
 assert cv_targets(frozenset({"a"}),("vi",1,()),fixture_idx,fixture)==["full","partial"]
 assert not cv_targets(frozenset({"b","c"}),("vi",1,()),fixture_idx,fixture)
 cv_existing={(r[0],r[1]) for r in kept};cv_counts=collections.Counter();cv_withheld=collections.Counter()
 for sl,tl in (("es","pt-BR"),("pt-BR","es")):
  for lemma,(senses,sig,forms) in sorted(cv_cells[sl].items()):
   kind,lexfile,classes=sig;src=cv_id(sl,lemma,senses,kind)
   if (sl,src) in cv_existing:continue
   targets=cv_targets(senses,sig,cv_index[tl],cv_cells[tl])
   direct_record=corroboration(sl,lemma,"v")
   target,corroborated=corroborated_target(targets,direct_record)
   if target is None:
    cv_withheld[sl+("/no_cover" if not targets else "/multiple_covers")]+=1;continue
   target_senses,_,_=cv_cells[tl][target];tgt=cv_id(tl,target,target_senses,kind)
   for lang,ident,lex in ((sl,src,lemma),(tl,tgt,target)):
    for (p,n,t),values in sorted(cv_cells[lang][lex][2].items()):
     for surface in sorted(values):
      origin="PortiLexicon-UD_directional_frame_verb" if lang=="pt-BR" else "UniMorph_historical_directional_frame_verb" if (lex,p,n,t) in historical_cells else "UniMorph_directional_frame_verb"
      add(lang,ident,kind,p,n,"-",t,surface,origin)
    add(lang,ident,kind,"-","-","-","infinitive",lex,"WordNet_attested_infinitive_lemma")
   kept.append((sl,src,tl,tgt,kind,kind,"__class_only__" if kind=="vt" else "-"));cv_existing.add((sl,src))
   if kind=="vt":auto_class_policy.append((sl,src,",".join(sorted(classes))))
   evidence.append({"source_language":sl,"source_id":src,"target_id":tgt,"source_lemma":lemma,"target_lemma":target,"shared_synsets":sorted(senses),"target_documented_synsets":sorted(target_senses),"generic_english_frames":[1,2] if kind=="vi" else [8],"verb_lexfile":lexfile,"argument_classes":list(classes),"curated_context":"unique directional complete documented sense coverage, same frame and lexical file, unique finite morphology; runtime explicit subject restrictions; UNREVIEWED"})
   if corroborated:
    evidence[-1]["direct_corroboration"]=direct_record
    direct_corroborated[sl+"/"+kind]+=1
   cv_counts[sl+"/"+kind]+=1
 morph_stats["direct_corroborated_wordnet_selection"]={"available_directional_records":len(direct_index),"available_relation_sets":len(relation_index),"resolved_multiple_targets":dict(direct_corroborated)}
 morph_stats["directional_sense_cover_verbs"]={"eligible":{l:len(v) for l,v in cv_cells.items()},"directional_maps":dict(cv_counts),"withheld":dict(cv_withheld)}
 # Direct bilingual lexical entries: separate directionally attested
 # source evidence, not a WordNet pivot. Never add competing duplicates
 # to already admitted paradigms or override their semantic identities.
 direct_evidence=[];direct_counts=collections.Counter();direct_rejected=collections.Counter()
 if direct_pairs or direct_index:
  active={(r[0],r[1]):r for r in kept}
  reserved_nom={l:{(lemma.casefold(),pos) for (lang,i),(lemma,pos) in specs.items() if lang==l and pos in ("noun","adj")} for l in ("es","pt-BR")}
  for ev in evidence:
   row=active.get((ev["source_language"],ev["source_id"]))
   if not row or row[4] not in ("noun","adj") or "source_lemma" not in ev:continue
   reserved_nom[row[0]].add((ev["source_lemma"].casefold(),row[4]))
   reserved_nom[row[2]].add((ev["target_lemma"].casefold(),row[5]))
  direct_citation_cells=set()
  def direct_cells(l,lemma,pos,citation_attested=False,partial=False):
   source=nom_forms["es"] if l=="es" else pt_nom
   cells={(g,n):set(source.get((lemma,pos,g,n),set())) for g in ("m","f") for n in ("sg","pl")}
   if l=="es":
    for k in cells:
     if not cells[k]:cells[k]=set(historical_nom.get((lemma,pos,*k),set()))
   if pos=="noun":
    genders={g for (g,n),v in cells.items() if v}
    if len(genders)!=1:return None
    g=next(iter(genders));keys=[(g,"sg"),(g,"pl")]
    if l=="es" and citation_attested and not cells[g,"sg"] and len(cells[g,"pl"])==1:
     cells[g,"sg"]={lemma};direct_citation_cells.add((l,lemma,pos,g,"sg"))
   else:
    keys=list(cells)
    # Reuse the already validated Spanish adjective citation-cell
    # derivation, never invent a new inflected surface for direct pairs.
    if l=="es" and lemma in adj_cells[l]:
     cells={k:set(v) for k,v in adj_cells[l][lemma][1].items()}
    elif l=="es" and citation_attested and not cells["m","sg"]:
     if all(len(cells[k])==1 for k in (("f","sg"),("m","pl"),("f","pl"))):
      cells["m","sg"]={lemma};direct_citation_cells.add((l,lemma,pos,"m","sg"))
     elif not cells["f","sg"] and lemma.endswith("e") and cells["m","pl"]==cells["f","pl"]=={lemma+"s"}:
      for g in ("m","f"):
       cells[g,"sg"]={lemma};direct_citation_cells.add((l,lemma,pos,g,"sg"))
   citation=keys[0] if pos=="noun" else ("m","sg")
   if cells[citation] and cells[citation]!={lemma}:return None
   if partial:
    return {k:cells[k] for k in keys if cells[k]}
   if any(len(cells[k])!=1 for k in keys):return None
   return {k:next(iter(cells[k])) for k in keys}
  for record in sorted(direct_pairs,key=lambda x:(x["pos"],x["es"],x["pt-BR"])):
   if record["pos"] not in ("n","a"):continue
   pos="noun" if record["pos"]=="n" else "adj"
   if any((record[l],pos) in reserved_nom[l] for l in ("es","pt-BR")):
    direct_rejected["existing_lexical_identity"]+=1;continue
   senses={l:wn_data[l].get((record[l],record["pos"]),set()) for l in ("es","pt-BR")}
   if senses["es"] and senses["pt-BR"] and senses["es"]!=senses["pt-BR"]:
    direct_rejected["competing_wordnet_senses"]+=1;continue
   cells={l:direct_cells(l,record[l],pos,True) for l in ("es","pt-BR")}
   if not all(cells.values()):direct_rejected["incomplete_paradigm"]+=1;continue
   if pos=="noun":
    classes={noun_classes.get(x) for ss in senses.values() for x in ss}
    # Grammatical gender need not agree across languages. Permit
    # differing genders only when BOTH documented sense inventories
    # identify exclusively nonhuman physical nouns. Unknown or animate
    # interpretations cannot justify gender-changing transfer.
    nonhuman={"artifact","food","plant","object","location"}
    gender_change=set(cells["es"])!=set(cells["pt-BR"])
    if classes&{"person","animal","body"} or (gender_change and (not all(senses.values()) or not classes or not classes<=nonhuman)):
     direct_rejected["human_or_gender_constraint"]+=1;continue
   ids={l:("es_" if l=="es" else "pt_")+"dbn_"+digest((record["pos"]+"|"+record[l]).encode())[:20] for l in ("es","pt-BR")}
   for l in ids:
    for (g,n),surface in sorted(cells[l].items()):
     origin="PortiLexicon_direct_bilingual" if l=="pt-BR" else "UniMorph_direct_bilingual" if surface in nom_forms[l].get((record[l],pos,g,n),set()) else "UniMorph_historical_direct_bilingual"
     if l=="es" and pos=="adj" and (record[l],g,n) in adj_headword_cells:origin="UniMorph_citation_headword_adjective"
     if pos=="noun":origin=noun_origin(l,record[l],g,n,origin)
     if (l,record[l],pos,g,n) in direct_citation_cells:origin="DBnary_citation_headword_"+pos
     add(l,ids[l],pos,"-",n,g,"-",surface,origin)
   for sl,tl in (("es","pt-BR"),("pt-BR","es")):
    kept.append((sl,ids[sl],tl,ids[tl],pos,pos,"-"))
    row={"source_language":sl,"source_id":ids[sl],"target_id":ids[tl],"source_lemma":record[sl],"target_lemma":record[tl],"shared_synsets":sorted(senses[sl]&senses[tl]),"direct_entry":record[sl+"_entry"] if sl=="es" else record["pt_entry"],"corroboration":record["pt_entry"] if sl=="es" else record["es_entry"],"source_senses":record.get("es_senses" if sl=="es" else "pt_senses",[]),"target_senses":record.get("pt_senses" if sl=="es" else "es_senses",[]),"quality":"UNREVIEWED"}
    evidence.append(row);direct_evidence.append(row);direct_counts[sl+"/"+pos]+=1
  # A directional dictionary relation is not automatically reversible.
  # Reuse existing target identities; add a source mapping only when
  # its explicit DBnary sense coverage and independent morphology are
  # complete and no documented WordNet inventory contradicts it.
  active={(r[0],r[1]):r for r in kept}
  known_nom_ids=collections.defaultdict(set)
  curated_nom={(l,lemma.casefold(),pos) for (l,_),(lemma,pos) in specs.items() if pos in ("noun","adj")}
  for ev in evidence:
   row=active.get((ev["source_language"],ev["source_id"]))
   if not row or row[4] not in ("noun","adj") or "source_lemma" not in ev:continue
   known_nom_ids[row[0],ev["source_lemma"],row[4]].add(row[1])
   known_nom_ids[row[2],ev["target_lemma"],row[5]].add(row[3])
  prior_forms=collections.defaultdict(set)
  for lang,ident,pos,person,n,g,tense,surface in formset:
   if pos in ("noun","adj"):prior_forms[lang,ident,pos].add((g,n,surface))
  directional_counts=collections.Counter();directional_rejected=collections.Counter()
  partial_direct_counts=collections.Counter();abstract_direct_counts=collections.Counter()
  partial_direct_rejected=collections.Counter()
  for partial_pass in (False,True):
   rejected_direction=partial_direct_rejected if partial_pass else directional_rejected
   for (sl,lemma,short_pos),record in sorted(direct_index.items()):
    if short_pos not in ("n","a"):continue
    tl,target=record["target_language"],record["target_lemma"]
    pos="noun" if short_pos=="n" else "adj"
    sk,tk=(sl,lemma,pos),(tl,target,pos)
    if sk in curated_nom or tk in curated_nom or known_nom_ids[sk]:
     rejected_direction["existing_or_curated_source_identity"]+=1;continue
    if len(known_nom_ids[tk])>1:
     rejected_direction["competing_target_identity"]+=1;continue
    ss=wn_data[sl].get((lemma,short_pos),set())
    ts=wn_data[tl].get((target,short_pos),set())
    if ss and ts and not ss<=ts:
     rejected_direction["competing_wordnet_senses"]+=1;continue
    if ss and not ts and len(ss)>1:
     rejected_direction["uncorroborated_multiple_source_synsets"]+=1;continue
    cells={sl:direct_cells(sl,lemma,pos,True,partial=True),tl:direct_cells(tl,target,pos,bool(ts) or (tl,target,short_pos) in direct_index,partial=True)}
    if not all(cells.values()):
     rejected_direction["incomplete_paradigm"]+=1;continue
    shared=nominal_cell_compatibility(cells[sl],cells[tl],pos)
    if not shared:rejected_direction["no_unique_shared_generation_cell"]+=1;continue
    complete_size=2 if pos=="noun" else 4
    partial=any(len(paradigm)!=complete_size or any(len(values)!=1 for values in paradigm.values())
                for paradigm in cells.values())
    if partial!=partial_pass:continue
    if partial and (not ss or ss!=ts):
     rejected_direction["partial_without_exact_independent_senses"]+=1;continue
    exact_abstract_class=None
    if pos=="noun":
     classes={noun_classes.get(x) for x in ss|ts}
     nonhuman={"artifact","food","plant","object","location"}
     abstract={"act","attribute","cognition","communication","event","feeling","motive",
               "phenomenon","process","quantity","relation","shape","state","substance","time"}
     if ss and ss==ts and len(classes)==1 and classes<=abstract:
      exact_abstract_class=next(iter(classes))
     if (not classes or not classes<=nonhuman) and not exact_abstract_class:
      rejected_direction["unverified_nonhuman_nominal_class"]+=1;continue
     genders={l:{g for g,n in paradigm} for l,paradigm in cells.items()}
     if genders[sl]!=genders[tl] and not (ss and ts):
      rejected_direction["unverified_gender_change"]+=1;continue
    def nominal_id(lang,lex):
     return ("es_" if lang=="es" else "pt_")+"dbn_"+digest((short_pos+"|"+lex).encode())[:20]
    src=nominal_id(sl,lemma);tgt=next(iter(known_nom_ids[tk])) if known_nom_ids[tk] else nominal_id(tl,target)
    if known_nom_ids[tk] and prior_forms[tl,tgt,pos]!={(g,n,surface) for (g,n),values in cells[tl].items() for surface in values}:
     rejected_direction["conflicting_target_paradigm"]+=1;continue
    for lang,ident,lex in ((sl,src,lemma),(tl,tgt,target)):
     for (g,n),values in sorted(cells[lang].items()):
      for surface in sorted(values):
       origin="PortiLexicon_direct_bilingual" if lang=="pt-BR" else "UniMorph_direct_bilingual" if surface in nom_forms[lang].get((lex,pos,g,n),set()) else "UniMorph_historical_direct_bilingual"
       if lang=="es" and pos=="adj" and (lex,g,n) in adj_headword_cells:origin="UniMorph_citation_headword_adjective"
       if pos=="noun":origin=noun_origin(lang,lex,g,n,origin)
       if (lang,lex,pos,g,n) in direct_citation_cells:origin="DBnary_citation_headword_"+pos
       add(lang,ident,pos,"-",n,g,"-",surface,origin)
       if partial:prior_forms[lang,ident,pos].add((g,n,surface))
    kept.append((sl,src,tl,tgt,pos,pos,"-"))
    if partial:known_nom_ids[sk].add(src);known_nom_ids[tk].add(tgt)
    row={"source_language":sl,"source_id":src,"target_id":tgt,"source_lemma":lemma,"target_lemma":target,"shared_synsets":sorted(ss&ts),"source_documented_synsets":sorted(ss),"target_documented_synsets":sorted(ts),"direct_corroboration":record,"attested_source_cells":[list(k) for k in sorted(cells[sl])],"attested_target_cells":[list(k) for k in sorted(cells[tl])],"shared_generation_cells":sorted(shared),"curated_context":"explicit directional DBnary sense coverage with attested nominal feature cells; no inferred reverse mapping; UNREVIEWED","quality":"UNREVIEWED"}
    if exact_abstract_class:
     row["exact_abstract_class"]=exact_abstract_class
     abstract_direct_counts[sl+"/"+exact_abstract_class]+=1
    evidence.append(row);direct_evidence.append(row);directional_counts[sl+"/"+pos]+=1
    if partial:partial_direct_counts[sl+"/"+pos]+=1
  morph_stats["direct_bilingual_nominal_alignment"]={"maps":dict(direct_counts),"withheld":dict(direct_rejected),"source_pairs":len(direct_pairs),"directional_maps":dict(directional_counts),"partial_directional_maps":dict(partial_direct_counts),"partial_directional_withheld":dict(partial_direct_rejected),"directional_withheld":dict(directional_rejected)}
  morph_stats["direct_bilingual_nominal_alignment"]["exact_abstract_maps"]=dict(abstract_direct_counts)
 # Context-dependent nominal transfer. Unlike whole-lemma alignment,
 # this admits several typed lexical readings for one source surface.
 # Every documented source synset must belong to a known nonhuman class.
 # A full lattice covers every class. An incomplete lattice is usable
 # only where the governing verb explicitly excludes every competing class.
 physical_context_classes={"artifact","food","plant","object","location"}
 contextual_classes=physical_context_classes|{"act","attribute","cognition","communication","event","feeling","motive","phenomenon","process","quantity","relation","shape","state","substance","time"}
 context_cells={};context_index={}
 for lang,source_forms in (("es",nom_forms["es"]),("pt-BR",pt_nom)):
  curated={lemma.casefold() for (l,_),(lemma,pos) in specs.items() if l==lang and pos=="noun"}
  by_lemma=collections.defaultdict(dict)
  for (lemma,pos,g,n),surfaces in source_forms.items():
   if pos=="noun":by_lemma[lemma][g,n]=surfaces
  context_cells[lang]={};context_index[lang]=collections.defaultdict(set)
  for lemma,cells in sorted(by_lemma.items()):
   if lemma in curated or not lemma.isalpha():continue
   senses=wn_data[lang].get((lemma,"n"),set())
   if not senses or any(noun_classes.get(syn) not in contextual_classes for syn in senses):continue
   genders={g for g,n in cells}
   if len(genders)!=1:continue
   gender=next(iter(genders))
   if cells.get((gender,"sg"))!={lemma} or len(cells.get((gender,"pl"),set()))!=1:continue
   groups=collections.defaultdict(set)
   for syn in senses:groups[noun_classes[syn]].add(syn)
   context_cells[lang][lemma]=(groups,gender,next(iter(cells[gender,"pl"])))
   if len(groups)==1:
    semantic_class,ss=next(iter(groups.items()))
    context_index[lang][semantic_class,frozenset(ss)].add(lemma)
 active={(r[0],r[1]):r for r in kept}
 known_ids=collections.defaultdict(set)
 for ev in evidence:
  row=active.get((ev["source_language"],ev["source_id"]))
  if not row or row[4]!="noun" or "source_lemma" not in ev:continue
  known_ids[row[0],ev["source_lemma"]].add(row[1])
  known_ids[row[2],ev["target_lemma"]].add(row[3])
 context_counts=collections.Counter();context_withheld=collections.Counter()
 scoped_context_counts=collections.Counter();scoped_context_rows=[]
 complete_noun_inventories={l:{frozenset(senses) for (_,pos),senses in entries.items() if pos=="n"}
                             for l,entries in wn_data.items()}
 for sl,tl in (("es","pt-BR"),("pt-BR","es")):
  for lemma,(groups,gender,plural) in sorted(context_cells[sl].items()):
   if len(groups)<2:continue
   if known_ids[sl,lemma]:
    context_withheld[sl+"/existing_identity"]+=1;continue
   plan=contextual_plan(groups,context_index[tl])
   abstract_context=not groups.keys()<=physical_context_classes
   scoped=plan is None or abstract_context
   bilingual=relation_index.get((sl,lemma,"n"),{})
   if abstract_context:
    # Abstract readings remain available only under an explicitly
    # licensed governing frame which excludes all competing classes.
    bilingual=corroboration(sl,lemma,"n") or {}
   if scoped:
    if frozenset().union(*groups.values()) in complete_noun_inventories[tl]:
     context_withheld[sl+"/potential_whole_lemma_transfer"]+=1;continue
    plan={}
    for semantic_class,senses in sorted(groups.items()):
     targets=context_index[tl].get((semantic_class,frozenset(senses)),set())
     if abstract_context:
      documented=set(bilingual.get("targets",{}))
      if bilingual.get("target_lemma"):documented.add(bilingual["target_lemma"])
      targets=targets&documented
     if len(targets)==1:
      target=next(iter(targets))
      if abstract_context or target in bilingual.get("targets",{}):plan[semantic_class]=target
    if not plan or len(set(plan.values()))!=len(plan):
     context_withheld[sl+"/incomplete_or_ambiguous_target_coverage"]+=1;continue
   if any(len(known_ids[tl,target])>1 or (abstract_context and any("_wnctx_" in i or "_wnobjctx_" in i for i in known_ids[tl,target])) for target in plan.values()):
    context_withheld[sl+"/competing_target_identity"]+=1;continue
   for semantic_class,target in sorted(plan.items()):
    senses=groups[semantic_class]
    src=("es_" if sl=="es" else "pt_")+"wnctx_"+digest((lemma+"|"+semantic_class+"|"+"|".join(sorted(senses))).encode())[:20]
    target_ids=known_ids[tl,target]
    if target_ids:tgt=next(iter(target_ids))
    elif len(senses)==1:
     tgt=("es_" if tl=="es" else "pt_")+"wn_"+next(iter(senses))[:-2]+"_"+digest(target.encode())[:12]
    else:tgt=poly_id(tl,target,tuple(sorted(senses)))
    _,tg,tp=context_cells[tl][target]
    for lang,ident,lex,g,pl in ((sl,src,lemma,gender,plural),(tl,tgt,target,tg,tp)):
     origin="UniMorph_contextual_noun" if lang=="es" else "PortiLexicon_contextual_noun"
     add(lang,ident,"noun","-","sg",g,"-",lex,noun_origin(lang,lex,g,"sg",origin))
     add(lang,ident,"noun","-","pl",g,"-",pl,noun_origin(lang,lex,g,"pl",origin))
    kept.append((sl,src,tl,tgt,"noun","noun","-"))
    known_ids[sl,lemma].add(src);known_ids[tl,target].add(tgt)
    record={"source_language":sl,"source_id":src,"target_id":tgt,"source_lemma":lemma,
            "target_lemma":target,"shared_synsets":sorted(senses),
            "complete_source_synsets":sorted(set().union(*groups.values()))}
    if scoped:
     competitors=sorted(groups.keys()-{semantic_class})
     scoped_context_rows.append((sl,src,semantic_class,",".join(competitors)))
     record.update(scoped_context_class=semantic_class,competing_context_classes=competitors,
                   direct_corroboration=bilingual,abstract_context=abstract_context,
                   curated_context="exact class-partitioned noun transfer only under an exclusive governing verb frame; UNREVIEWED")
    else:
     record.update(context_class=semantic_class,
                   curated_context="complete class-partitioned source lattice; exact independently documented target sense set per class; UNREVIEWED")
    evidence.append(record)
    counts=scoped_context_counts if scoped else context_counts
    counts[sl+"/readings"]+=1
   counts[sl+"/lemmas"]+=1
 morph_stats["contextual_nominal_lattice"]={"eligible":{l:len(v) for l,v in context_cells.items()},"admitted":dict(context_counts),"withheld":dict(context_withheld)}
 morph_stats["contextual_nominal_lattice"]["exclusive_verb_frame"]=dict(scoped_context_counts)
 # Feature-cell nominal transfer: the whole-paradigm requirement used
 # by earlier passes excluded mass nouns, plural-only items and valid
 # singular/adjective cells merely because an unrelated inflection was
 # missing. Preserve attested cells only; the existing typed generator
 # must abstain if the requested target gender/number has no unique form.
 # No previously admitted lexical identity or form is overwritten.
 nominal_cells={};nominal_senses={};nominal_index={}
 safe_noun_files=set(range(3,29))-{5,8,14,18}
 for lang,source_forms in (("es",nom_forms["es"]),("pt-BR",pt_nom)):
  cells=collections.defaultdict(lambda:collections.defaultdict(set))
  for (lemma,pos,g,n),surfaces in source_forms.items():
   if lemma.isalpha() and pos in ("noun","adj"):
    cells[lemma,pos][g,n].update(surfaces)
  if lang=="es":
   for (lemma,pos,g,n),surfaces in historical_nom.items():
    if lemma.isalpha() and pos in ("noun","adj") and not cells[lemma,pos].get((g,n)):
     cells[lemma,pos][g,n].update(surfaces)
   for lemma,g,n in adj_headword_cells:
    cells[lemma,"adj"][g,n].add(lemma)
  nominal_cells[lang]={};nominal_senses[lang]={};nominal_index[lang]=collections.defaultdict(set)
  for (lemma,pos),paradigm in sorted(cells.items()):
   short="n" if pos=="noun" else "a"
   senses=frozenset(wn_data[lang].get((lemma,short),set()))
   # A noun must have a stable grammatical gender and only nonanimate
   # documented senses. Unknown semantic gender does not justify transfer.
   if pos=="noun":
    if not senses or not {lexfiles.get(x) for x in senses}<=safe_noun_files:continue
    if len({g for (g,n),v in paradigm.items() if v})!=1:continue
   if not senses:continue
   if not paradigm or not any(paradigm.values()):continue
   # Preserve plural-only entries. If a singular/citation cell is
   # available, require the dictionary headword to be one attested form.
   citation={surface for (g,n),v in paradigm.items() if n=="sg" and (pos=="noun" or g=="m") for surface in v}
   if citation and lemma not in citation:continue
   nominal_cells[lang][lemma,pos]=dict(paradigm);nominal_senses[lang][lemma,pos]=senses
   nominal_index[lang][pos,senses].add(lemma)
 active={(r[0],r[1]):r for r in kept}
 known_nom=collections.defaultdict(set)
 curated_nom={(l,lemma.casefold(),pos) for (l,_),(lemma,pos) in specs.items() if pos in ("noun","adj")}
 for ev in evidence:
  row=active.get((ev["source_language"],ev["source_id"]))
  if not row or row[4] not in ("noun","adj") or "source_lemma" not in ev:continue
  known_nom[row[0],ev["source_lemma"],row[4]].add(row[1])
  known_nom[row[2],ev["target_lemma"],row[5]].add(row[3])
 runtime_cells=collections.defaultdict(lambda:collections.defaultdict(set))
 for lang,ident,pos,person,n,g,tense,surface in formset:
  if pos in ("noun","adj"):runtime_cells[lang,ident,pos][g,n].add(surface)
 partial_counts=collections.Counter();partial_rejected=collections.Counter()
 for sl,tl in (("es","pt-BR"),("pt-BR","es")):
  for (lemma,pos),source in sorted(nominal_cells[sl].items()):
   sk=(sl,lemma,pos)
   source_ids=known_nom[sk]
   if sk in curated_nom or len(source_ids)>1 or any((sl,ident) in active or "_wnctx_" in ident for ident in source_ids):
    continue
   senses=nominal_senses[sl][lemma,pos]
   direct=corroboration(sl,lemma,"n" if pos=="noun" else "a")
   targets=sorted(nominal_index[tl].get((pos,senses),set()))
   target,corroborated=corroborated_target(targets,direct)
   if target is None:
    partial_rejected[sl+("/no_exact_set" if not targets else "/ambiguous_target")]+=1;continue
   tk=(tl,target,pos);target_ids=known_nom[tk]
   if tk in curated_nom or len(target_ids)>1 or any("_wnctx_" in ident for ident in target_ids):
    partial_rejected[sl+"/existing_target_ambiguity"]+=1;continue
   def new_id(lang,lex):
    return ("es_" if lang=="es" else "pt_")+"wncell_"+digest((pos+"|"+lex+"|"+"|".join(sorted(senses))).encode())[:20]
   src=next(iter(source_ids)) if source_ids else new_id(sl,lemma)
   tgt=next(iter(target_ids)) if target_ids else new_id(tl,target)
   sc=runtime_cells[sl,src,pos] if source_ids else source
   tc=runtime_cells[tl,tgt,pos] if target_ids else nominal_cells[tl][target,pos]
   shared=nominal_cell_compatibility(sc,tc,pos)
   if not shared:
    partial_rejected[sl+"/no_shared_generation_cell"]+=1;continue
   for lang,identifier,lex,paradigm,exists in ((sl,src,lemma,sc,bool(source_ids)),(tl,tgt,target,tc,bool(target_ids))):
    if exists:continue
    for (g,n),surfaces in sorted(paradigm.items()):
     for surface in sorted(surfaces):
      if lang=="pt-BR":origin="PortiLexicon_attested_nominal_cell"
      elif (lex,g,n) in adj_headword_cells and pos=="adj":origin="UniMorph_citation_headword_adjective"
      elif pos=="noun":origin=noun_origin(lang,lex,g,n,"UniMorph_attested_nominal_cell")
      elif surface in nom_forms[lang].get((lex,pos,g,n),set()):origin="UniMorph_attested_nominal_cell"
      else:origin="UniMorph_historical_attested_nominal_cell"
      add(lang,identifier,pos,"-",n,g,"-",surface,origin)
      runtime_cells[lang,identifier,pos][g,n].add(surface)
   row=(sl,src,tl,tgt,pos,pos,"-")
   kept.append(row);active[sl,src]=row
   known_nom[sk].add(src);known_nom[tk].add(tgt)
   record={"source_language":sl,"source_id":src,"target_id":tgt,"source_lemma":lemma,"target_lemma":target,"shared_synsets":sorted(senses),"target_documented_synsets":sorted(senses),"attested_source_cells":[list(k) for k in sorted(sc)],"attested_target_cells":[list(k) for k in sorted(tc)],"shared_generation_cells":sorted(shared),"curated_context":"exact complete documented senses, independently attested feature cells, missing cells abstain; UNREVIEWED"}
   if corroborated:record["direct_corroboration"]=direct
   evidence.append(record);partial_counts[sl+"/"+pos]+=1
 morph_stats["nominal_feature_cell_alignment"]={"eligible":{l:len(v) for l,v in nominal_cells.items()},"maps":dict(partial_counts),"withheld":dict(partial_rejected)}
 # Directional lexical aliases into existing, uniquely realizable
 # target identities. Earlier passes excluded curated targets and
 # treated a missing target-side paradigm as a need for a new identity.
 # Reuse the target's actual feature cells instead; do not create
 # duplicate target analyses or infer the reverse direction.
 alias_target_ids={k:set(v) for k,v in known_nom.items()}
 for (lang,ident),(lemma,pos) in specs.items():
  if pos in ("noun","adj") and runtime_cells.get((lang,ident,pos)):
   alias_target_ids.setdefault((lang,lemma.casefold(),pos),set()).add(ident)
 alias_counts=collections.Counter();alias_withheld=collections.Counter();alias_records=[]
 for sl,tl in (("es","pt-BR"),("pt-BR","es")):
  for (lemma,pos),source in sorted(nominal_cells[sl].items()):
   sk=(sl,lemma,pos)
   if sk in curated_nom or alias_target_ids.get(sk):continue
   ss=nominal_senses[sl][lemma,pos]
   relation=corroboration(sl,lemma,"n" if pos=="noun" else "a")
   documented=set(relation.get("targets",{})) if relation else set()
   if relation and relation.get("target_lemma"):documented.add(relation["target_lemma"])
   # Complete exact senses are sufficient for a lexical alias. A wider
   # target needs an independent direct dictionary relation and a
   # compatible complete source sense set, never partial overlap.
   targets=set(nominal_index[tl].get((pos,ss),set()))|documented
   eligible={}
   for target in sorted(targets):
    tk=(tl,target,pos);ids=alias_target_ids.get(tk,set())
    if len(ids)!=1 or (target,pos) not in nominal_senses[tl]:continue
    tid=next(iter(ids))
    if "_wnctx_" in tid or "_wnobjctx_" in tid:continue
    ts=nominal_senses[tl][target,pos]
    if ss!=ts:
     if target not in documented or not ss<=ts:continue
     if pos=="noun":
      sc={lexfiles.get(x) for x in ss};tc={lexfiles.get(x) for x in ts}
      if sc!=tc or None in sc:continue
    target_cells=runtime_cells.get((tl,tid,pos),{})
    shared=nominal_cell_compatibility(source,target_cells,pos)
    if not shared:continue
    eligible[target]=(tid,ts,shared)
   selected=[x for x in eligible if x in documented]
   if len(selected)==1:target=selected[0]
   elif len(eligible)==1:target=next(iter(eligible))
   else:
    alias_withheld[sl+("/multiple_targets" if eligible else "/no_reusable_target")]+=1;continue
   tid,ts,shared=eligible[target]
   src=("es_" if sl=="es" else "pt_")+"wnalias_"+digest((pos+"|"+lemma+"|"+"|".join(sorted(ss))).encode())[:20]
   for (g,n),surfaces in sorted(source.items()):
    for surface in sorted(surfaces):
     origin="PortiLexicon_attested_lexical_alias" if sl=="pt-BR" else noun_origin(sl,lemma,g,n,"UniMorph_attested_lexical_alias") if pos=="noun" else "UniMorph_citation_headword_adjective" if (lemma,g,n) in adj_headword_cells else "UniMorph_attested_lexical_alias" if surface in nom_forms[sl].get((lemma,pos,g,n),set()) else "UniMorph_historical_attested_lexical_alias"
     add(sl,src,pos,"-",n,g,"-",surface,origin)
   kept.append((sl,src,tl,tid,pos,pos,"-"))
   known_nom[sk].add(src)
   for cell,values in source.items():runtime_cells[sl,src,pos][cell].update(values)
   record={"source_language":sl,"source_id":src,"target_id":tid,"source_lemma":lemma,"target_lemma":target,
     "shared_synsets":sorted(ss),"target_documented_synsets":sorted(ts),
     "shared_generation_cells":sorted(shared),"existing_target_identity":True,
     "curated_context":"complete documented source senses, reused target paradigm, no inferred reverse mapping; UNREVIEWED"}
   if target in documented:record["direct_corroboration"]=relation
   evidence.append(record);alias_records.append(record);alias_counts[sl+"/"+pos]+=1
 morph_stats["directional_lexical_aliases"]={"maps":dict(alias_counts),"withheld":dict(alias_withheld)}
 # Natural-kind nominal inventory. Animal denotations are distinct from
 # people, artifacts and food; a noun with any non-animal documented
 # reading is not automatically assigned this type. Exact complete
 # cross-language senses and attested target agreement are required.
 # Personal-a/animacy-sensitive object slots remain withheld.
 animal_cells={};animal_senses={};animal_index={}
 for l,source_forms in (("es",nom_forms["es"]),("pt-BR",pt_nom)):
  by_lemma=collections.defaultdict(lambda:collections.defaultdict(set))
  for (lemma,pos,g,n),surfaces in source_forms.items():
   if pos=="noun" and lemma.isalpha():by_lemma[lemma][g,n].update(surfaces)
  if l=="es":
   for (lemma,pos,g,n),surfaces in historical_nom.items():
    if pos=="noun" and lemma.isalpha() and not by_lemma[lemma].get((g,n)):
     by_lemma[lemma][g,n].update(surfaces)
  animal_cells[l]={};animal_senses[l]={};animal_index[l]=collections.defaultdict(set)
  for lemma,cells in sorted(by_lemma.items()):
   senses=frozenset(wn_data[l].get((lemma,"n"),set()))
   if not senses or any(noun_classes.get(x)!="animal" for x in senses):continue
   if len({g for g,n in cells})!=1:continue
   citation={v for (g,n),surfaces in cells.items() if n=="sg" for v in surfaces}
   if citation and lemma not in citation:continue
   if not cells:continue
   animal_cells[l][lemma]=dict(cells);animal_senses[l][lemma]=senses
   animal_index[l][senses].add(lemma)
 animal_records=[];animal_counts=collections.Counter();animal_withheld=collections.Counter()
 animal_existing={k:set(v) for k,v in known_nom.items()}
 def animal_id(l,lemma,senses):
  return ("es_" if l=="es" else "pt_")+"wnanimal_"+digest((lemma+"|"+"|".join(sorted(senses))).encode())[:20]
 for sl,tl in (("es","pt-BR"),("pt-BR","es")):
  for lemma,source in sorted(animal_cells[sl].items()):
   sk=(sl,lemma,"noun")
   if sk in curated_nom or animal_existing.get(sk):continue
   senses=animal_senses[sl][lemma]
   eligible={}
   for target in sorted(animal_index[tl].get(senses,set())):
    tk=(tl,target,"noun");ids=animal_existing.get(tk,set())
    if len(ids)>1 or tk in curated_nom:continue
    tid=next(iter(ids)) if ids else animal_id(tl,target,senses)
    if "_wnctx_" in tid or "_wnobjctx_" in tid:continue
    target_cells=runtime_cells.get((tl,tid,"noun"),{}) if ids else animal_cells[tl][target]
    shared=nominal_cell_compatibility(source,target_cells,"noun")
    if shared:eligible[target]=(tid,target_cells,shared,bool(ids))
   target,corroborated=corroborated_target(sorted(eligible),corroboration(sl,lemma,"n"))
   if target is None:
    animal_withheld[sl+("/multiple_targets" if eligible else "/no_exact_target")]+=1;continue
   tid,target_cells,shared,reuse=eligible[target]
   src=animal_id(sl,lemma,senses)
   for lang,ident,lex,cells,exists in ((sl,src,lemma,source,False),(tl,tid,target,target_cells,reuse)):
    if exists:continue
    for (g,n),surfaces in sorted(cells.items()):
     for surface in sorted(surfaces):
      origin="PortiLexicon_attested_animal_kind" if lang=="pt-BR" else noun_origin(lang,lex,g,n,"UniMorph_attested_animal_kind")
      add(lang,ident,"noun","-",n,g,"-",surface,origin)
   kept.append((sl,src,tl,tid,"noun","noun","-"))
   known_nom[sk].add(src);known_nom[tl,target,"noun"].add(tid)
   record={"source_language":sl,"source_id":src,"target_id":tid,"source_lemma":lemma,"target_lemma":target,
       "shared_synsets":sorted(senses),"target_documented_synsets":sorted(senses),
       "shared_generation_cells":sorted(shared),"exact_animal_kind":True,
       "curated_context":"all documented readings are exact natural-kind noun equivalents; object animacy scope withheld; UNREVIEWED"}
   if corroborated:record["direct_corroboration"]=corroboration(sl,lemma,"n")
   evidence.append(record);animal_records.append(record);animal_counts[sl]+=1
 morph_stats["animal_kind_nominal_alignment"]={"maps":dict(animal_counts),"withheld":dict(animal_withheld)}
 morph_stats["panlex_corroboration"]={"eligible_records":len(panlex_index),"eligible_edges":sum(len(x["targets"]) for x in panlex_index.values())}
 # Language-specific valency expansion. In contrast to the English
 # frame gates, a verb may have multiple grammatical frames in the
 # dictionary. Only exact direct-object pairs attested independently
 # in BOTH languages are licensed by this entry. Never assume that
 # missing observations imply intransitivity or a negative judgment.
 active_map={(r[0],r[1]):r for r in kept}
 reserved={l:{lemma.casefold() for (lang,i),(lemma,pos) in specs.items() if lang==l and pos.startswith("v")} | {"ir","querer","poder"} for l in ("es","pt-BR")}
 noun_links={l:collections.defaultdict(set) for l in ("es","pt-BR")}
 context_noun_links={l:collections.defaultdict(set) for l in noun_links}
 for ev in evidence:
  sl=ev["source_language"];row=active_map.get((sl,ev["source_id"]))
  if not row:continue
  _,src,tl,tgt,sp,tp,_=row
  if "source_lemma" not in ev or "target_lemma" not in ev:continue
  lemma=ev["source_lemma"];target=ev["target_lemma"]
  if sp.startswith("v"):
   reserved[sl].add(lemma.casefold());reserved[tl].add(target.casefold())
  if sp!="noun" or tp!="noun":continue
  # Exact already admitted directional noun IDs, with all known senses
  # nonhuman. Restrict to physical classes to avoid leísmo and personal a.
  physical={"artifact","food","plant","object","location"}
  source_classes={noun_classes.get(x) for x in wn_data[sl].get((lemma,"n"),set())}
  target_classes={noun_classes.get(x) for x in wn_data[tl].get((target,"n"),set())}
  source_senses=wn_data[sl].get((lemma,"n"),set())
  target_senses=wn_data[tl].get((target,"n"),set())
  # Abstract objects can be licensed by an exact observed lexical
  # argument (not a generalized class). All senses must be preserved,
  # and person/animal/group readings cannot bypass personal-a policy.
  abstract_files={4,7,9,10,11,12,16,19,22,23,24,25,26,27,28}
  exact_abstract=bool(source_senses) and source_senses==target_senses and {lexfiles.get(s) for s in source_senses}<=abstract_files
  if (source_classes and target_classes and source_classes<=physical and target_classes<=physical) or exact_abstract:
   noun_links[sl][lemma].add((src,tgt,target))
  # An already admitted noun can also witness a context-specific verb
  # mapping when both noun inventories occupy the same semantic class.
  # This never grants use with any other member of that class.
  if source_senses&target_senses and len(source_classes)==1 and source_classes==target_classes:
   semantic_class=next(iter(source_classes))
   if semantic_class is not None and semantic_class not in {"person","animal","body"}:
    context_noun_links[sl][lemma].add((src,tgt,target))
 ud_cells={};ud_index={};ud_complete={}
 for l in ("es","pt-BR"):
  cells=collections.defaultdict(dict)
  for (lemma,p,n,t),values in verb_forms[l].items():
   if lemma in ud_candidates[l] and lemma not in reserved[l]:cells[lemma][p,n,t]=values
  required={("1","sg","present"),("3","sg","present"),("1","pl","present"),("3","pl","present")}
  if l=="es":required.add(("2","sg","present"))
  ud_cells[l]={};ud_index[l]=collections.defaultdict(set);ud_complete[l]=set()
  for lemma,forms in sorted(cells.items()):
   complete=all(len(forms.get(k,set()))==1 for k in required)
   if not complete and len(forms.get(("3","sg","present"),set()))!=1:continue
   senses=frozenset(wn_data[l][(lemma,"v")])
   files=frozenset(verb_lexfiles.get(x) for x in senses)
   if (not senses or None in files) and lemma not in direct_verb_targets[l]:continue
   ud_cells[l][lemma]=(senses,files,forms)
   if complete:
    ud_complete[l].add(lemma)
    for syn in senses:ud_index[l][syn].add(lemma)
 def ud_id(l,lemma,contextual):
  prefix="framet_udctx_" if contextual else "framet_ud_"
  return ("es_" if l=="es" else "pt_")+prefix+digest(lemma.encode())[:20]
 ud_counts=collections.Counter();ud_withheld=collections.Counter();ud_evidence=[];ud_funnel=collections.Counter()
 contextual_ud_counts=collections.Counter()
 for sl,tl in (("es","pt-BR"),("pt-BR","es")):
  for lemma,(senses,files,forms) in sorted(ud_cells[sl].items()):
   choices=[]
   targets=set.intersection(*(set(ud_index[tl].get(syn,set())) for syn in sorted(senses))) if senses else set()
   direct_target=direct_verb_targets[sl].get(lemma)
   if direct_target in ud_cells[tl]:targets.add(direct_target)
   direct_relation=corroboration(sl,lemma,"v")
   contextual_target=None
   if direct_relation:
    documented=set(direct_relation.get("targets",{}))
    if direct_relation.get("target_lemma"):documented.add(direct_relation["target_lemma"])
    if len(documented)==1:
     contextual_target=next(iter(documented))
     if contextual_target in ud_cells[tl]:targets.add(contextual_target)
   if targets:ud_funnel[sl+"/with_target_paradigm"]+=1
   for target in sorted(targets):
    ts,tf,_=ud_cells[tl][target]
    entire_inventory=(not senses or not ts or senses<=ts) if target==direct_target else files==tf and senses<=ts
    entire_inventory=entire_inventory and lemma in ud_complete[sl] and target in ud_complete[tl]
    context_senses=senses&ts&possible_vt if target==contextual_target else set()
    if not entire_inventory and not context_senses:continue
    ud_funnel[sl+"/compatible_target_sense"]+=1
    pairs=set()
    scoped_pairs=set()
    for noun in ud_objects[sl][lemma]:
     if entire_inventory:
      links=noun_links[sl].get(noun,set())
      if len(links)==1:
       src,tgt,other=next(iter(links))
       ud_funnel[sl+"/mapped_source_object"]+=1
       if other in ud_objects[tl][target]:pairs.add((src,tgt,noun,other))
     if context_senses:
      links=context_noun_links[sl].get(noun,set())
      if len(links)==1:
       src,tgt,other=next(iter(links))
       if other in ud_objects[tl][target]:scoped_pairs.add((src,tgt,noun,other))
    if pairs or scoped_pairs:choices.append((target,pairs,scoped_pairs-pairs,context_senses))
   if len(choices)!=1:
    ud_withheld[sl+("/no_common_frame" if not choices else "/multiple_targets")]+=1;continue
   target,pairs,scoped_pairs,context_senses=choices[0]
   src=ud_id(sl,lemma,bool(scoped_pairs));tgt=ud_id(tl,target,bool(scoped_pairs))
   for lang,ident,lex in ((sl,src,lemma),(tl,tgt,target)):
    for (p,n,t),values in sorted(ud_cells[lang][lex][2].items()):
     for surface in sorted(values):
      origin="PortiLexicon-UD_attested_object_verb" if lang=="pt-BR" else "UniMorph_historical_attested_object_verb" if (lex,p,n,t) in historical_cells else "UniMorph_attested_object_verb"
      add(lang,ident,"vt",p,n,"-",t,surface,origin)
    add(lang,ident,"vt","-","-","-","infinitive",lex,"WordNet_attested_infinitive_lemma")
   all_pairs=pairs|scoped_pairs
   kept.append((sl,src,tl,tgt,"vt","vt",",".join(sorted({p[0][3:] for p in all_pairs}))))
   record={"source_language":sl,"source_id":src,"target_id":tgt,"source_lemma":lemma,"target_lemma":target,"shared_synsets":sorted(senses&ud_cells[tl][target][0]),"source_documented_synsets":sorted(senses),"target_documented_synsets":sorted(ud_cells[tl][target][0]),"object_pairs":[list(p) for p in sorted(all_pairs)],"object_pair_sources":[{"source_lemma":p[2],"target_lemma":p[3],"source_corpora":sorted(ud_object_sources[sl,lemma,p[2]]),"target_corpora":sorted(ud_object_sources[tl,target,p[3]])} for p in sorted(all_pairs)],"evidence":"independent UD training basic obj and explicit nsubj annotations; no source sentences reproduced","quality":"UNREVIEWED","direct_bilingual_corroboration":direct_verb_targets[sl].get(lemma)==target}
   if scoped_pairs:
    record["contextual_verb_evidence"]={"direct_relation":direct_relation,"shared_transitive_synsets":sorted(context_senses),"exact_object_pairs":[list(p) for p in sorted(scoped_pairs)]}
    contextual_ud_counts[sl]+=len(scoped_pairs)
   ud_evidence.append(record);evidence.append(record);ud_counts[sl]+=1
 morph_stats["ud_direct_object_alignment"]={"observed_verbs":{l:len(v) for l,v in ud_objects.items()},"observed_pairs":{l:sum(map(len,v.values())) for l,v in ud_objects.items()},"eligible_paradigms":{l:len(v) for l,v in ud_cells.items()},"directional_maps":dict(ud_counts),"withheld":dict(ud_withheld),"alignment_funnel":dict(ud_funnel)}
 morph_stats["contextual_ud_exact_object_pairs"]=dict(contextual_ud_counts)
 # Frame-scoped nominal transfer. The noun need not have one universal
 # translation: require a complete documented sense cover within an
 # explicitly licensed object class, or a complete source sense cover,
 # plus a direct dictionary relation and independent object evidence on
 # both sides. The reading is never available to an unrelated predicate.
 exact_object_rows=set();exact_object_evidence=[]
 explicit_classes={(l,i):set(classes.split(",")) for l,i,classes in rows(HERE/"argument-classes.tsv",3)}
 nominal_mapping_keys={(r[0],r[1]) for r in kept if r[4]=="noun"}
 predicate_records={(ev["source_language"],ev["source_id"]):ev for ev in evidence if "source_lemma" in ev and "target_lemma" in ev}
 object_choices=collections.defaultdict(list)
 for sl,src,tl,tgt,sp,tp,_ in list(kept):
  if sp!="vt" or tp!="vt" or (sl,src) not in specs:continue
  ev=predicate_records.get((sl,src))
  if not ev:continue
  verb,target_verb=ev["source_lemma"],ev["target_lemma"]
  for noun in sorted(ud_objects[sl][verb]):
   if (noun,"noun") not in nominal_cells[sl] or (sl,noun,"noun") in curated_nom:continue
   if any((sl,i) in nominal_mapping_keys for i in known_nom[sl,noun,"noun"]):continue
   if known_nom[sl,noun,"noun"]:continue
   relation=corroboration(sl,noun,"n")
   if not relation:continue
   documented=set(relation.get("targets",{}))
   if relation.get("target_lemma"):documented.add(relation["target_lemma"])
   source_senses=nominal_senses[sl][noun,"noun"]
   cls=explicit_classes.get((sl,src),set())
   selected={syn for syn in source_senses if noun_classes.get(syn) in cls} if cls else set()
   for target in sorted(documented&ud_objects[tl][target_verb]):
    if (target,"noun") not in nominal_cells[tl]:continue
    target_senses=nominal_senses[tl][target,"noun"]
    coverage=source_senses if source_senses<=target_senses else selected
    if not coverage or not coverage<=target_senses:continue
    # No cross-class guessing: a scoped reading requires complete
    # coverage of every sense admitted by the curated predicate class.
    if coverage!=source_senses and any(noun_classes.get(syn) is None for syn in source_senses):continue
    if not nominal_cell_compatibility(nominal_cells[sl][noun,"noun"],nominal_cells[tl][target,"noun"],"noun"):continue
    object_choices[sl,src,noun].append((target,coverage,relation,verb,target_verb,tgt))
 grouped=collections.defaultdict(list);scoped_object_withheld=collections.Counter()
 for (sl,governing_verb_id,noun),choices in sorted(object_choices.items()):
  if len(choices)!=1:
   scoped_object_withheld[sl+"/competing_context_targets"]+=1;continue
  target,coverage,relation,verb,target_verb,target_verb_id=choices[0]
  grouped[sl,noun,target].append((governing_verb_id,target_verb_id,verb,target_verb,coverage,relation))
 def object_context_id(l,lemma,other):
  pair=(lemma,other) if l=="es" else (other,lemma)
  return ("es_" if l=="es" else "pt_")+"wnobjctx_"+digest("|".join(pair).encode())[:20]
 for (sl,noun,target),frames in sorted(grouped.items()):
  tl="pt-BR" if sl=="es" else "es"
  src=object_context_id(sl,noun,target);tgt=object_context_id(tl,target,noun)
  for lang,ident,lemma in ((sl,src,noun),(tl,tgt,target)):
   for (g,n),surfaces in sorted(nominal_cells[lang][lemma,"noun"].items()):
    for surface in sorted(surfaces):
     origin="PortiLexicon_attested_scoped_object" if lang=="pt-BR" else noun_origin(lang,lemma,g,n,"UniMorph_attested_scoped_object")
     add(lang,ident,"noun","-",n,g,"-",surface,origin)
  kept.append((sl,src,tl,tgt,"noun","noun","-"))
  senses=set()
  for governing_verb_id,target_verb_id,verb,target_verb,coverage,relation in frames:
   senses.update(coverage)
   row=(sl,src,governing_verb_id,tgt,target_verb_id)
   exact_object_rows.add(row)
   exact_object_evidence.append({"row":list(row),"source_lemma":noun,"target_lemma":target,
     "source_verb":verb,"target_verb":target_verb,"covered_synsets":sorted(coverage),
     "source_corpora":sorted(ud_object_sources[sl,verb,noun]),
     "target_corpora":sorted(ud_object_sources[tl,target_verb,target]),
     "direct_relation":relation,"quality":"UNREVIEWED"})
  evidence.append({"source_language":sl,"source_id":src,"target_id":tgt,"source_lemma":noun,"target_lemma":target,
    "shared_synsets":sorted(senses),"source_documented_synsets":sorted(nominal_senses[sl][noun,"noun"]),
    "target_documented_synsets":sorted(nominal_senses[tl][target,"noun"]),
    "curated_context":"exact governing predicate object scope; independent UD and direct bilingual dictionary evidence; UNREVIEWED"})
 morph_stats["frame_scoped_nominal_transfer"]={"directional_maps":dict(collections.Counter(k[0] for k in grouped)),
    "predicate_object_frames":dict(collections.Counter(r[0] for r in exact_object_rows)),
    "withheld":dict(scoped_object_withheld)}
 # Joint predicate/object alignment: a globally unique verb translation
 # is not required. Enumerate direct bilingual targets and positive UD
 # object witnesses, then admit a target only when the complete lexical
 # object slot distinguishes it. Unknown noun readings are also scoped
 # to this exact predicate; unrelated object or nominal slots abstain.
 current_mappings={(r[0],r[1]):r for r in kept}
 source_verbs={l:set() for l in ("es","pt-BR")}
 for ev in evidence:
  sl=ev["source_language"];row=current_mappings.get((sl,ev["source_id"]))
  if row and row[4].startswith("v") and "source_lemma" in ev:source_verbs[sl].add(ev["source_lemma"])
 joint_cells={l:collections.defaultdict(dict) for l in source_verbs}
 for l in joint_cells:
  for (lemma,person,number,tense),values in verb_forms[l].items():
   if lemma in ud_candidates[l]:joint_cells[l][lemma][person,number,tense]=values
 def direct_targets(record):
  if not record:return set()
  targets=set(record.get("targets",{}))
  if record.get("target_lemma"):targets.add(record["target_lemma"])
  return targets
 joint_choices=collections.defaultdict(list)
 joint_rejected=collections.Counter()
 for sl,tl in (("es","pt-BR"),("pt-BR","es")):
  for lemma,forms in sorted(joint_cells[sl].items()):
   if lemma in source_verbs[sl] or lemma in {"ir","querer","poder","ser","estar","haber","ter","tener"}:continue
   ss=wn_data[sl].get((lemma,"v"),set())
   relation=corroboration(sl,lemma,"v")
   for target in sorted(direct_targets(relation)&joint_cells[tl].keys()):
    ts=wn_data[tl].get((target,"v"),set())
    shared=ss&ts&possible_vt
    if not shared:continue
    tf=joint_cells[tl][target]
    if not any(len(forms.get(k,set()))==len(tf.get(k,set()))==1 for k in (("1","sg","present"),("3","sg","present"),("3","pl","past"))):continue
    for noun in sorted(ud_objects[sl][lemma]):
     # First use a previously admitted unscoped noun identity. A
     # competing lexical reading is never selected by enumeration order.
     links=noun_links[sl].get(noun,set())
     existing=[(ns,nt,other,False,None) for ns,nt,other in links if other in ud_objects[tl][target]]
     if len(links)>1:continue
     if not existing and known_nom[sl,noun,"noun"]:continue
     choices=existing
     if not choices:
      if (sl,noun,"noun") in curated_nom or (noun,"noun") not in nominal_cells[sl]:continue
      nrel=corroboration(sl,noun,"n")
      nss=nominal_senses[sl][noun,"noun"]
      for other in sorted(direct_targets(nrel)&ud_objects[tl][target]):
       if (other,"noun") not in nominal_cells[tl]:continue
       nts=nominal_senses[tl][other,"noun"]
       if not nss or not nss<=nts:continue
       if not nominal_cell_compatibility(nominal_cells[sl][noun,"noun"],nominal_cells[tl][other,"noun"],"noun"):continue
       choices.append((object_context_id(sl,noun,other),object_context_id(tl,other,noun),other,True,nrel))
     for ns,nt,other,scoped,nrel in choices:
      joint_choices[sl,lemma,noun].append((target,ns,nt,other,scoped,nrel,shared,relation))
 joint_groups=collections.defaultdict(list)
 for (sl,lemma,noun),choices in sorted(joint_choices.items()):
  if len(choices)!=1:
   joint_rejected[sl+"/competing_predicate_object_targets"]+=1;continue
  target,ns,nt,other,scoped,nrel,shared,relation=choices[0]
  joint_groups[sl,lemma,target].append((ns,nt,noun,other,scoped,nrel,shared,relation))
 def joint_verb_id(l,lemma,other):
  pair=(lemma,other) if l=="es" else (other,lemma)
  return ("es_" if l=="es" else "pt_")+"framet_udctx_pair_"+digest("|".join(pair).encode())[:20]
 joint_counts=collections.Counter()
 for (sl,lemma,target),pairs in sorted(joint_groups.items()):
  tl="pt-BR" if sl=="es" else "es"
  src,tgt=joint_verb_id(sl,lemma,target),joint_verb_id(tl,target,lemma)
  for l,ident,lex in ((sl,src,lemma),(tl,tgt,target)):
   for (person,number,tense),values in sorted(joint_cells[l][lex].items()):
    for surface in sorted(values):
     origin="PortiLexicon-UD_attested_joint_object_verb" if l=="pt-BR" else "UniMorph_historical_attested_joint_object_verb" if (lex,person,number,tense) in historical_cells else "UniMorph_attested_joint_object_verb"
     add(l,ident,"vt",person,number,"-",tense,surface,origin)
   add(l,ident,"vt","-","-","-","infinitive",lex,"WordNet_attested_infinitive_lemma")
  kept.append((sl,src,tl,tgt,"vt","vt",",".join(sorted({p[0][3:] for p in pairs}))))
  for ns,nt,noun,other,scoped,nrel,shared,relation in pairs:
   if not scoped:continue
   if (sl,ns) not in current_mappings:
    for lang,ident,lex in ((sl,ns,noun),(tl,nt,other)):
     for (g,n),surfaces in sorted(nominal_cells[lang][lex,"noun"].items()):
      for surface in sorted(surfaces):
       origin="PortiLexicon_attested_joint_object" if lang=="pt-BR" else noun_origin(lang,lex,g,n,"UniMorph_attested_joint_object")
       add(lang,ident,"noun","-",n,g,"-",surface,origin)
    nr=(sl,ns,tl,nt,"noun","noun","-")
    kept.append(nr);current_mappings[sl,ns]=nr
    evidence.append({"source_language":sl,"source_id":ns,"target_id":nt,"source_lemma":noun,"target_lemma":other,
        "shared_synsets":sorted(nominal_senses[sl][noun,"noun"]),"curated_context":"joint exact predicate/object scope, no free nominal reading; UNREVIEWED"})
   row=(sl,ns,src,nt,tgt)
   exact_object_rows.add(row)
   exact_object_evidence.append({"row":list(row),"source_lemma":noun,"target_lemma":other,
        "source_verb":lemma,"target_verb":target,
        "covered_synsets":sorted(nominal_senses[sl][noun,"noun"]),
        "source_corpora":sorted(ud_object_sources[sl,lemma,noun]),
        "target_corpora":sorted(ud_object_sources[tl,target,other]),"direct_relation":nrel,"quality":"UNREVIEWED"})
  record={"source_language":sl,"source_id":src,"target_id":tgt,"source_lemma":lemma,"target_lemma":target,
      "shared_synsets":sorted(set().union(*(p[6] for p in pairs))),
      "object_pairs":[list(p[:4]) for p in pairs],
      "object_pair_sources":[{"source_lemma":p[2],"target_lemma":p[3],
          "source_corpora":sorted(ud_object_sources[sl,lemma,p[2]]),
          "target_corpora":sorted(ud_object_sources[tl,target,p[3]])} for p in pairs],
      "contextual_verb_evidence":{"direct_relation":pairs[0][7],"exact_joint_scope":True},
      "quality":"UNREVIEWED","evidence":"unique target per exact source object slot; direct bilingual relation, shared transitive WordNet sense, independent UD witnesses in both directions"}
  evidence.append(record);ud_evidence.append(record);joint_counts[sl+"/verbs"]+=1;joint_counts[sl+"/object_pairs"]+=len(pairs)
 morph_stats["joint_predicate_object_alignment"]={"admitted":dict(joint_counts),"withheld":dict(joint_rejected)}
 # Independent intransitive transfer: all documented senses must have
 # the positive generic subject frame and an exact target inventory.
 # The actual Iberian uses come from separately annotated training data.
 # Never override a previous transitive/intransitive lexical identity.
 iv_reserved={l:set(reserved[l]) for l in reserved}
 for ev in ud_evidence:
  sl=ev["source_language"];tl="pt-BR" if sl=="es" else "es"
  iv_reserved[sl].add(ev["source_lemma"]);iv_reserved[tl].add(ev["target_lemma"])
 iv_cells={};iv_index={}
 for l in ("es","pt-BR"):
  cells=collections.defaultdict(dict)
  for (lemma,p,n,t),values in verb_forms[l].items():
   if lemma in ud_iv_candidates[l] and lemma not in iv_reserved[l]:cells[lemma][p,n,t]=values
  required={("1","sg","present"),("3","sg","present"),("1","pl","present"),("3","pl","present")}
  if l=="es":required.add(("2","sg","present"))
  iv_cells[l]={};iv_index[l]=collections.defaultdict(set)
  for lemma,forms in sorted(cells.items()):
   if any(len(forms.get(k,set()))!=1 for k in required):continue
   senses=frozenset(wn_data[l][lemma,"v"])
   iv_cells[l][lemma]=(senses,forms);iv_index[l][senses].add(lemma)
 iv_counts=collections.Counter();iv_rejected=collections.Counter()
 for sl,tl in (("es","pt-BR"),("pt-BR","es")):
  for lemma,(senses,forms) in sorted(iv_cells[sl].items()):
   targets=sorted(iv_index[tl].get(senses,set()))
   target,corroborated=corroborated_target(targets,corroboration(sl,lemma,"v"))
   if target is None:
    iv_rejected[sl+("/no_exact_cover" if not targets else "/multiple_targets")]+=1;continue
   def iv_id(l,lex):
    return ("es_" if l=="es" else "pt_")+"framev_ud_"+digest(lex.encode())[:20]
   src,tgt=iv_id(sl,lemma),iv_id(tl,target)
   for lang,ident,lex in ((sl,src,lemma),(tl,tgt,target)):
    for (p,n,t),values in sorted(iv_cells[lang][lex][1].items()):
     for surface in sorted(values):
      origin="PortiLexicon-UD_attested_intransitive" if lang=="pt-BR" else "UniMorph_historical_attested_intransitive" if (lex,p,n,t) in historical_cells else "UniMorph_attested_intransitive"
      add(lang,ident,"vi",p,n,"-",t,surface,origin)
    add(lang,ident,"vi","-","-","-","infinitive",lex,"WordNet_attested_infinitive_lemma")
   kept.append((sl,src,tl,tgt,"vi","vi","-"))
   record={"source_language":sl,"source_id":src,"target_id":tgt,"source_lemma":lemma,"target_lemma":target,"shared_synsets":sorted(senses),"target_documented_synsets":sorted(senses),"source_corpora":sorted(ud_iv_sources[sl,lemma]),"target_corpora":sorted(ud_iv_sources[tl,target]),"evidence":"positive complete finite intransitive UD construction in each language; generic subject frame 2 on every documented WordNet sense","quality":"UNREVIEWED"}
   if corroborated:record["direct_corroboration"]=corroboration(sl,lemma,"v")
   ud_evidence.append(record);evidence.append(record);iv_counts[sl]+=1
 morph_stats["ud_intransitive_alignment"]={"observed_verbs":{l:len(v) for l,v in ud_intransitives.items()},"eligible_paradigms":{l:len(v) for l,v in iv_cells.items()},"directional_maps":dict(iv_counts),"withheld":dict(iv_rejected)}
 # Productive direct-object classes are licensed by positive independent
 # Iberian annotations, not guessed from English verb lexical domains.
 # Require two distinct unambiguous object lemmas per class in each
 # language, exact complete verb sense inventories and the generic
 # direct-object frame on EVERY documented verb sense. This is a
 # productivity witness, not a frequency threshold or learned model.
 productive_classes={"act","artifact","attribute","cognition","communication","event","feeling","food","location","motive","object","phenomenon","plant","process","quantity","relation","shape","state","substance","time"}
 def observed_classes(lang,lemma):
  result=collections.defaultdict(set)
  for noun in ud_objects[lang].get(lemma,set()):
   senses=wn_data[lang].get((noun,"n"),set())
   classes={noun_classes.get(syn) for syn in senses}
   if len(classes)==1 and classes<=productive_classes:
    result[next(iter(classes))].add(noun)
  return {k:v for k,v in result.items() if len(v)>=2}
 active_verbs={l:set(reserved[l]) for l in reserved}
 for record in ud_evidence:
  sl=record["source_language"];tl="pt-BR" if sl=="es" else "es"
  active_verbs[sl].add(record["source_lemma"]);active_verbs[tl].add(record["target_lemma"])
 class_cells={};class_index={}
 for l in ("es","pt-BR"):
  class_cells[l]={};class_index[l]=collections.defaultdict(set)
  for lemma,(senses,files,forms) in sorted(ud_cells[l].items()):
   if lemma not in ud_complete[l] or lemma in active_verbs[l] or not senses or not senses<=possible_vt:continue
   classes=observed_classes(l,lemma)
   if not classes:continue
   class_cells[l][lemma]=(senses,forms,classes)
   class_index[l][senses].add(lemma)
 class_counts=collections.Counter();class_rejected=collections.Counter()
 for sl,tl in (("es","pt-BR"),("pt-BR","es")):
  for lemma,(senses,forms,classes) in sorted(class_cells[sl].items()):
   targets=sorted(t for t in class_index[tl].get(senses,set()) if classes.keys()&class_cells[tl][t][2].keys())
   direct=corroboration(sl,lemma,"v")
   target,corroborated=corroborated_target(targets,direct)
   if target is None:
    class_rejected[sl+("/no_common_class" if not targets else "/multiple_targets")]+=1;continue
   other=class_cells[tl][target][2];common=sorted(classes.keys()&other.keys())
   def class_id(lang,lex):
    return ("es_" if lang=="es" else "pt_")+"framet_udclass_"+digest(lex.encode())[:20]
   src,tgt=class_id(sl,lemma),class_id(tl,target)
   for lang,ident,lex in ((sl,src,lemma),(tl,tgt,target)):
    for (p,n,t),values in sorted(class_cells[lang][lex][1].items()):
     for surface in sorted(values):
      origin="PortiLexicon-UD_productive_object_verb" if lang=="pt-BR" else "UniMorph_historical_productive_object_verb" if (lex,p,n,t) in historical_cells else "UniMorph_productive_object_verb"
      add(lang,ident,"vt",p,n,"-",t,surface,origin)
    add(lang,ident,"vt","-","-","-","infinitive",lex,"WordNet_attested_infinitive_lemma")
   kept.append((sl,src,tl,tgt,"vt","vt","__class_only__"))
   auto_class_policy.append((sl,src,",".join(common)))
   record={"source_language":sl,"source_id":src,"target_id":tgt,"source_lemma":lemma,"target_lemma":target,"shared_synsets":sorted(senses),"target_documented_synsets":sorted(senses),"argument_classes":common,"class_witnesses":{k:{"source":{n:sorted(ud_object_sources[sl,lemma,n]) for n in sorted(classes[k])},"target":{n:sorted(ud_object_sources[tl,target,n]) for n in sorted(other[k])}} for k in common},"evidence":"positive productive direct-object class evidence in independent UD training corpora; all documented senses share generic WordNet frame 8","quality":"UNREVIEWED"}
   if corroborated:record["direct_corroboration"]=direct
   evidence.append(record);ud_evidence.append(record);class_counts[sl]+=1
 morph_stats["productive_ud_object_class_alignment"]={"eligible_paradigms":{l:len(v) for l,v in class_cells.items()},"directional_maps":dict(class_counts),"withheld":dict(class_rejected)}
 # Fill finite cells only when TWO separate training corpora attest
 # exactly the same surface and feature tuple. This is a late pass:
 # existing lexical choices, source identities and inflections are not
 # regenerated, and no unsupported lexical frame becomes usable.
 ud_finite_support={};ud_finite_records=[]
 for l,keys in (("es",("ud-es-train","ud-es-ancora-train")),("pt-BR",("ud-pt-train","ud-pt-porttinari-train"))):
  observed=[]
  for key in keys:
   with (a.cache/key).open(encoding="utf-8") as source:forms,commands=ud_finite_feature_cells(source,l)
   observed.append(forms);imperatives[l].update(commands)
  ap_key="apertium-es-morphology" if l=="es" else "apertium-pt-morphology"
  for cell,support in independently_supported_cells(observed,keys,ap_morph[l]["finite"],ap_key).items():
   ud_finite_support[l,*cell]=support
 fixture="1\tleemos\tleer\tVERB\t_\tMood=Ind|Number=Plur|Person=1|Tense=Pres|VerbForm=Fin\t0\troot\t_\t_"
 assert ud_finite_feature_cells([fixture],"es")[0]=={("leer","1","pl","present"):{"leemos"}}
 assert not ud_finite_feature_cells([fixture.replace("Mood=Ind","Mood=Imp")],"es")[0]
 assert not ud_finite_feature_cells([fixture.replace("VerbForm=Fin","VerbForm=Inf")],"es")[0]
 assert not ud_finite_feature_cells([fixture.replace("Person=1","Person=2")],"pt-BR")[0]
 predicate_evidence={(ev["source_language"],ev["source_id"]):ev for ev in evidence}
 verb_identity_lemmas=collections.defaultdict(set)
 for sl,src,tl,tgt,sp,tp,_ in kept:
  ev=predicate_evidence.get((sl,src))
  if not ev or not ev.get("source_lemma") or not ev.get("target_lemma"):continue
  if sp not in {"vi","vt","vp","vc","vcl"} or tp not in {"vi","vt","vp","vc","vcl"}:continue
  for l,ident,lex,pos in ((sl,src,ev["source_lemma"],sp),(tl,tgt,ev["target_lemma"],tp)):
   verb_identity_lemmas[l,ident,pos].add(lex.casefold())
 current_finite=collections.defaultdict(set)
 for l,ident,pos,p,n,g,t,surface in formset:
  if pos in {"vi","vt","vp","vc","vcl"}:current_finite[l,ident,pos,p,n,t].add(surface)
 supported_by_lemma=collections.defaultdict(list)
 for (l,lemma,p,n,t),(surface,keys) in sorted(ud_finite_support.items()):
  supported_by_lemma[l,lemma].append((p,n,t,surface,keys))
 ud_finite_counts=collections.Counter()
 for (l,ident,pos),lemmas in sorted(verb_identity_lemmas.items()):
  if len(lemmas)!=1 or "udctx_" in ident:continue
  lemma=next(iter(lemmas))
  for p,n,t,surface,keys in supported_by_lemma[l,lemma]:
   # Do not add an ambiguous cell, even if the pack previously withheld
   # its surface. Only genuinely missing cells qualify.
   if current_finite[l,ident,pos,p,n,t] or verb_forms[l].get((lemma,p,n,t)):continue
   if t=="subj_future" and l!="pt-BR":continue
   if surface in imperatives[l] or (any(k.startswith("apertium-") for k in keys) and surface in ap_commands[l]):continue
   add(l,ident,pos,p,n,"-",t,surface,"Apertium_UD_corroborated_finite_cell" if any(k.startswith("apertium-") for k in keys) else "UD_independent_finite_cell")
   current_finite[l,ident,pos,p,n,t].add(surface)
   ud_finite_records.append({"language":l,"identity":ident,"lemma":lemma,"pos":pos,"person":p,
    "number":n,"tense":t,"surface":surface,"sources":list(keys),"apertium_witnesses":ap_morph[l]["finite"].get((lemma,p,n,t),(None,[]))[1] if any(k.startswith("apertium-") for k in keys) else [],"scope":"missing finite cell; no new lexical sense"})
   ud_finite_counts[l+"/"+t]+=1
 morph_stats["independent_finite_cells"]={"corroborated_cells":len(ud_finite_support),"added":dict(ud_finite_counts)}
 # The Spanish present perfect and Brazilian present ter + participle
 # have different temporal readings. Only past anterior and conditional
 # perfect are licensed here. Participles cannot fill finite or passive
 # adjective slots and never inherit object/subject gender or number.
 perfect_lemmas={l:set() for l in ("es","pt-BR")}
 perfect_pairs=[]
 for sl,src,tl,tgt,sp,tp,_ in kept:
  if sp not in {"vt","vi","vp"} or tp not in {"vt","vi","vp"}:continue
  record=predicate_evidence.get((sl,src))
  if not record or not record.get("source_lemma") or src.endswith("_like"):continue
  left=record["source_lemma"].casefold();right=record["target_lemma"].casefold()
  if not left.isalpha() or not right.isalpha():continue
  perfect_pairs.append(((sl,src,sp,left),(tl,tgt,tp,right)))
  perfect_lemmas[sl].add(left);perfect_lemmas[tl].add(right)
 participles={
  "es":participial_cells(a.cache/"spa","es",perfect_lemmas["es"]),
  "pt-BR":participial_cells(a.cache/"portilex-verbs","pt-BR",perfect_lemmas["pt-BR"]),
 }
 perfect_counts=collections.Counter();passive_counts=collections.Counter()
 for pair in perfect_pairs:
  cells=[participles[lang].get(lemma,{}) for lang,_,_,lemma in pair]
  if all(c.get(("m","sg")) for c in cells):
   for (lang,ident,pos,_),paradigm in zip(pair,cells):
    origin="UniMorph_invariant_perfect_participle" if lang=="es" else "PortiLexicon-UD_invariant_perfect_participle"
    for surface in sorted(paradigm["m","sg"]):
     add(lang,ident,pos,"-","-","-","participle",surface,origin)
   perfect_counts[pair[0][0]]+=1
  if all(cells) and all(entry[2]=="vt" for entry in pair):
   for (lang,ident,pos,_),paradigm in zip(pair,cells):
    origin="UniMorph_agreeing_passive_participle" if lang=="es" else "PortiLexicon-UD_agreeing_passive_participle"
    for (g,n),values in sorted(paradigm.items()):
     for surface in sorted(values):add(lang,ident,pos,"-",n,g,"passive_participle",surface,origin)
   passive_counts[pair[0][0]]+=1
 for lang,lemma in (("es","haber"),("pt-BR","ter")):
  for (lex,p,n,t),surfaces in sorted(verb_forms[lang].items()):
   if lex!=lemma or t not in {"imperfect","conditional"}:continue
   for surface in sorted(surfaces):
    origin="authored_perfect_auxiliary_from_UniMorph" if lang=="es" else "authored_perfect_auxiliary_from_PortiLexicon"
    add(lang,"perfect","aux",p,n,"-",t,surface,origin)
 # An invariant participial copula composes with the already licensed
 # past-anterior / conditional perfect. This is distinct from present
 # perfect (whose temporal semantics differ across the two languages).
 # Recover literal invariant or masculine-singular participial cells
 # from pinned sources; reject competing surface variants.
 copular_participles=collections.defaultdict(lambda:collections.defaultdict(set))
 for lang,key in (("es","spa"),("es","spa-historical"),("pt-BR","portilex-verbs"),("pt-BR","portilex-aux")):
  with (a.cache/key).open(encoding="utf-8") as source:
   for line in source:
    fields=line.rstrip("\r\n").split("\t")
    if len(fields)!=3:continue
    lemma,surface,tags=fields if lang=="es" else (fields[1],fields[0],fields[2])
    lemma=norm(lemma).casefold();surface=norm(surface).casefold()
    if lemma not in {"ser","estar"} or not surface.isalpha():continue
    fs=set(tags.split(";" if lang=="es" else "|"))
    if lang=="es":
     valid=fs in ({"V","V.PTCP","PST","MASC","SG"},{"V.PTCP","PST","MASC","SG"},{"V","V.PTCP","PST"},{"V.PTCP","PST"})
    else:valid=fs in ({"VerbForm=Part"},{"VerbForm=Part","Gender=Masc","Number=Sing"})
    if valid:copular_participles[lang,lemma][surface].add(key)
 perfect_copula_evidence=[]
 for lemma,identity in (("ser","be_identity"),("estar","be_state")):
  left=copular_participles["es",lemma];right=copular_participles["pt-BR",lemma]
  if len(left)!=1 or len(right)!=1:continue
  if not any(row[:6]==("es","es_"+identity,"pt-BR","pt_"+identity,"vc","vc") for row in kept):continue
  if not any(row[:6]==("pt-BR","pt_"+identity,"es","es_"+identity,"vc","vc") for row in kept):continue
  for lang,ident,observed in (("es","es_"+identity,left),("pt-BR","pt_"+identity,right)):
   surface,keys=next(iter(observed.items()))
   add(lang,ident,"vc","-","-","-","participle",surface,"attested_invariant_copular_participle")
   perfect_copula_evidence.append({"language":lang,"identity":ident,"lemma":lemma,"surface":surface,"sources":sorted(keys),"scope":"invariant past-anterior and conditional-perfect copular constituent"})
 morph_stats["perfect_copular_participles"]=len(perfect_copula_evidence)
 morph_stats["compound_perfect_directional_predicates"]=dict(perfect_counts)
 morph_stats["agreeing_passive_directional_predicates"]=dict(passive_counts)
 # CLDR territory identity supplies the lexical equivalence. Independently
 # annotated spatial uses supply the article policy for each locale.
 # Mixed article usage or no observation means there is no position-neutral
 # generation policy, so withhold that label in both directions.
 territory_labels={l:territory_names(a.cache/key) for l,key in (("es","cldr-es"),("pt-BR","cldr-pt"))}
 territory_witnesses=collections.defaultdict(set)
 for lang,source in (("es","ud-es-train"),("es","ud-es-ancora-train"),
                     ("pt-BR","ud-pt-train"),("pt-BR","ud-pt-porttinari-train")):
  for label,articles in geographical_article_evidence(a.cache/source,lang,set(territory_labels[lang].values())).items():
   for article in articles:territory_witnesses[lang,label,article].add(source)
 territory_records=[]
 for code in sorted(territory_labels["es"].keys()&territory_labels["pt-BR"].keys()):
  labels={l:table[code] for l,table in territory_labels.items()}
  options={l:{article for article in ("-","m","f","unsupported") if (l,label,article) in territory_witnesses}
           for l,label in labels.items()}
  if any(len(values)!=1 or "unsupported" in values for values in options.values()):continue
  ids={l:("es_" if l=="es" else "pt_")+"territory_"+code.lower() for l in labels}
  articles={l:next(iter(values)) for l,values in options.items()}
  for l,label in labels.items():
   add(l,ids[l],"place","-","sg",articles[l],"-",label,"CLDR_territory_name_and_UD_article_policy")
  for sl,tl in (("es","pt-BR"),("pt-BR","es")):
   kept.append((sl,ids[sl],tl,ids[tl],"place","place","-"))
  territory_records.append({"territory_code":code,"labels":labels,"article_gender":articles,
    "article_sources":{l:sorted(territory_witnesses[l,labels[l],article]) for l,article in articles.items()},
    "quality":"UNREVIEWED"})
 morph_stats["geographical_location_names"]={"labels":{l:len(v) for l,v in territory_labels.items()},"paired":len(territory_records)}
 # AnCora supplies an explicit person tag. Independently annotated
 # Portuguese proper-name spans corroborate the exact written label.
 # No spelling conversion, fuzzy aliases, single given names or
 # guessed gender enter the common proper-person inventory.
 es_person_names=ud_proper_person_spans(a.cache/"ud-es-ancora-train",True)
 pt_name_sources=collections.defaultdict(set)
 for source in ("ud-pt-train","ud-pt-porttinari-train"):
  for name in ud_proper_person_spans(a.cache/source,False):pt_name_sources[name].add(source)
 proper_people=[]
 for name in sorted(es_person_names&pt_name_sources.keys()):
  key="person_name_"+digest(name.encode())[:20]
  es_id,pt_id="es_"+key,"pt_"+key
  provenance_label="UD_AnCora_and_Brazilian_exact_person_name"
  add("es",es_id,"person_name","-","sg","-","-",name,provenance_label)
  add("pt-BR",pt_id,"person_name","-","sg","-","-",name,provenance_label)
  kept.extend((("es",es_id,"pt-BR",pt_id,"person_name","person_name","-"),
               ("pt-BR",pt_id,"es",es_id,"person_name","person_name","-")))
  proper_people.append({"name":name,"source_ids":{"es":es_id,"pt-BR":pt_id},
                        "sources":{"es":["ud-es-ancora-train"],"pt-BR":sorted(pt_name_sources[name])}})
 morph_stats["corroborated_proper_person_names"]=len(proper_people)
 # Independent nominal morphology supplement. The base dictionaries
 # often omit a feature cell or an entire lemma. Require the same
 # surface and grammatical annotation in both independent training
 # corpora for the language; do not infer a plural, adjective gender,
 # or lemma from a neighboring frozen sentence.
 ud_nominal_support={}
 for l,keys in (("es",("ud-es-train","ud-es-ancora-train")),("pt-BR",("ud-pt-train","ud-pt-porttinari-train"))):
  observed=[]
  for key in keys:
   with (a.cache/key).open(encoding="utf-8") as source:observed.append(ud_nominal_feature_cells(source))
  ap_key="apertium-es-morphology" if l=="es" else "apertium-pt-morphology"
  for cell,support in independently_supported_cells(observed,keys,ap_morph[l]["nominal"],ap_key).items():
   ud_nominal_support[l,*cell]=support
 assert ud_nominal_feature_cells(["1\tlibros\tlibro\tNOUN\t_\tGender=Masc|Number=Plur\t0\troot\t_\t_"])=={("libro","noun","m","pl"):{"libros"}}
 assert not ud_nominal_feature_cells(["1\tgrandes\tgrande\tADJ\t_\tGender=Masc,Fem|Number=Plur\t0\troot\t_\t_"])
 all_cells={l:collections.defaultdict(dict) for l in ("es","pt-BR")}
 for l,source in (("es",nom_forms["es"]),("pt-BR",pt_nom)):
  for (lemma,pos,g,n),values in source.items():
   if lemma.isalpha() and pos in ("noun","adj"):all_cells[l][lemma,pos][g,n]=set(values)
  if l=="es":
   for (lemma,pos,g,n),values in historical_nom.items():
    if lemma.isalpha() and pos in ("noun","adj") and not all_cells[l][lemma,pos].get((g,n)):
     all_cells[l][lemma,pos][g,n]=set(values)
 for (l,lemma,pos,g,n),(surface,keys) in sorted(ud_nominal_support.items()):
  cells=all_cells[l][lemma,pos]
  if not cells.get((g,n)):cells[g,n]={surface}
 def safe_nominal_inventory(l,lemma,pos):
  ss=frozenset(wn_data[l].get((lemma,"n" if pos=="noun" else "a"),set()))
  if not ss:return None
  if pos=="noun" and (not {lexfiles.get(s) for s in ss}<=safe_noun_files or
    len({g for g,n in all_cells[l][lemma,pos]})!=1):return None
  citation={s for (g,n),v in all_cells[l][lemma,pos].items() if n=="sg" and (pos=="noun" or g=="m") for s in v}
  if citation and lemma not in citation:return None
  return ss
 existing_cells=collections.defaultdict(lambda:collections.defaultdict(set))
 for l,ident,pos,person,n,g,tense,surface in formset:
  if pos in ("noun","adj"):existing_cells[l,ident,pos][g,n].add(surface)
 identities=collections.defaultdict(set);identity_lemmas=collections.defaultdict(set)
 mapping_by_id={(r[0],r[1]):r for r in kept}
 for ev in evidence:
  row=mapping_by_id.get((ev["source_language"],ev["source_id"]))
  if not row or row[4] not in ("noun","adj") or "source_lemma" not in ev:continue
  for l,ident,lemma,pos in ((row[0],row[1],ev["source_lemma"],row[4]),(row[2],row[3],ev["target_lemma"],row[5])):
   identities[l,lemma,pos].add(ident);identity_lemmas[l,ident,pos].add(lemma)
 ud_cell_records=[];ud_new_records=[];ud_morph_counts=collections.Counter()
 # Fill only missing cells for established nonhuman, unscoped identities.
 for (l,lemma,pos),ids in sorted(identities.items()):
  if len(ids)!=1 or (l,lemma,pos) in curated_nom:continue
  ident=next(iter(ids))
  if len(identity_lemmas[l,ident,pos])!=1 or "_wnctx_" in ident or "_wnobjctx_" in ident:continue
  if not safe_nominal_inventory(l,lemma,pos):continue
  known=existing_cells[l,ident,pos]
  for g,n in sorted(all_cells[l][lemma,pos]):
   support=ud_nominal_support.get((l,lemma,pos,g,n))
   if not support or known.get((g,n)):continue
   surface,keys=support
   if all_cells[l][lemma,pos][g,n]!={surface}:continue
   if pos=="noun" and {k[0] for k in known}!={g}:continue
   origin="Apertium_UD_corroborated_nominal_cell" if any(k.startswith("apertium-") for k in keys) else "UD_independent_nominal_cell"
   add(l,ident,pos,"-",n,g,"-",surface,origin)
   known[g,n].add(surface)
   ud_cell_records.append({"language":l,"sense":ident,"lemma":lemma,"pos":pos,"gender":g,"number":n,"surface":surface,"sources":list(keys),"apertium_witnesses":ap_morph[l]["nominal"].get((lemma,pos,g,n),(None,[]))[1] if any(k.startswith("apertium-") for k in keys) else [],"scope":"missing cell of established lexical identity"})
   ud_morph_counts[l+"/existing_cells"]+=1
 # Reopen the lexical gate for missing identities only when the
 # enriched morphology permits an exact independently documented
 # sense-equivalent target. Reuse an existing identity where possible.
 enriched={};enriched_index={}
 for l in all_cells:
  enriched[l]={};enriched_index[l]=collections.defaultdict(set)
  for (lemma,pos),cells in sorted(all_cells[l].items()):
   if (l,lemma,pos) in curated_nom:continue
   ss=safe_nominal_inventory(l,lemma,pos)
   if not ss:continue
   enriched[l][lemma,pos]=ss
   enriched_index[l][pos,ss].add(lemma)
 def new_nominal_id(l,lemma,pos,ss):
  return ("es_" if l=="es" else "pt_")+"wnudcell_"+digest((pos+"|"+lemma+"|"+"|".join(sorted(ss))).encode())[:20]
 def emit_enriched(l,ident,lemma,pos,cells):
  for (g,n),values in sorted(cells.items()):
   for surface in sorted(values):
    support=ud_nominal_support.get((l,lemma,pos,g,n))
    ordinary=nom_forms["es"] if l=="es" else pt_nom
    if surface in ordinary.get((lemma,pos,g,n),set()):
     origin=noun_origin(l,lemma,g,n,"UniMorph_attested_nominal_cell" if l=="es" else "PortiLexicon_attested_nominal_cell") if pos=="noun" else "UniMorph_attested_nominal_cell" if l=="es" else "PortiLexicon_attested_nominal_cell"
    elif l=="es" and surface in historical_nom.get((lemma,pos,g,n),set()):origin="UniMorph_historical_attested_nominal_cell"
    elif support and surface==support[0]:
     origin="Apertium_UD_corroborated_nominal_cell" if any(k.startswith("apertium-") for k in support[1]) else "UD_independent_nominal_cell"
     ud_cell_records.append({"language":l,"sense":ident,"lemma":lemma,"pos":pos,"gender":g,"number":n,"surface":surface,"sources":list(support[1]),"apertium_witnesses":ap_morph[l]["nominal"].get((lemma,pos,g,n),(None,[]))[1] if any(k.startswith("apertium-") for k in support[1]) else [],"scope":"new exact-sense nominal identity"})
    else:continue
    add(l,ident,pos,"-",n,g,"-",surface,origin);existing_cells[l,ident,pos][g,n].add(surface)
 for sl,tl in (("es","pt-BR"),("pt-BR","es")):
  for (lemma,pos),ss in sorted(enriched[sl].items()):
   sk=(sl,lemma,pos)
   source_ids=identities.get(sk,set())
   if len(source_ids)>1 or any((sl,i) in mapping_by_id or "_wnctx_" in i or "_wnobjctx_" in i for i in source_ids):continue
   source=existing_cells[sl,next(iter(source_ids)),pos] if source_ids else all_cells[sl][lemma,pos]
   targets={}
   for target in sorted(enriched_index[tl].get((pos,ss),set())):
    tk=(tl,target,pos);target_ids=identities.get(tk,set())
    if len(target_ids)>1 or any("_wnctx_" in i or "_wnobjctx_" in i for i in target_ids):continue
    tc=existing_cells[tl,next(iter(target_ids)),pos] if target_ids else all_cells[tl][target,pos]
    if not nominal_cell_compatibility(source,tc,pos):continue
    # This pass is specifically a new attestation pathway. Existing
    # unchanged morphology is left to the prior lexical selectors.
    def supplemented(l,lex,p,paradigm):
     ordinary=nom_forms["es"] if l=="es" else pt_nom
     return any((l,lex,p,g,n) in ud_nominal_support and
       not ordinary.get((lex,p,g,n)) and (l!="es" or not historical_nom.get((lex,p,g,n))) for g,n in paradigm)
    if not (supplemented(sl,lemma,pos,source) or supplemented(tl,target,pos,tc)):continue
    targets[target]=(target_ids,tc)
   target,corroborated=corroborated_target(sorted(targets),corroboration(sl,lemma,"n" if pos=="noun" else "a"))
   if target is None:continue
   target_ids,tc=targets[target]
   src=next(iter(source_ids)) if source_ids else new_nominal_id(sl,lemma,pos,ss)
   tgt=next(iter(target_ids)) if target_ids else new_nominal_id(tl,target,pos,ss)
   if not source_ids:emit_enriched(sl,src,lemma,pos,source)
   if not target_ids:emit_enriched(tl,tgt,target,pos,tc)
   if not nominal_cell_compatibility(existing_cells[sl,src,pos],existing_cells[tl,tgt,pos],pos):continue
   row=(sl,src,tl,tgt,pos,pos,"-");kept.append(row);mapping_by_id[sl,src]=row
   identities[sk].add(src);identities[tl,target,pos].add(tgt)
   record={"source_language":sl,"source_id":src,"target_id":tgt,"source_lemma":lemma,"target_lemma":target,
      "shared_synsets":sorted(ss),"target_documented_synsets":sorted(ss),
      "curated_context":"exact complete lexical senses with corroborated UD nominal feature supplement; UNREVIEWED"}
   if corroborated:record["direct_corroboration"]=corroboration(sl,lemma,"n" if pos=="noun" else "a")
   evidence.append(record);ud_new_records.append(record);ud_morph_counts[sl+"/"+pos]+=1
 morph_stats["independent_ud_nominal_morphology"]={"attested_cells":len(ud_nominal_support),"admitted":dict(ud_morph_counts)}
 # Complete direct dictionary coverage with cross-resource evidence.
 # WordNet is not exhaustive in either language. Its absence is not
 # evidence of a conflicting meaning, but a positive contradiction
 # is a veto. Admit only source-sense-complete DBnary records with a
 # pinned PanLex or typed Apertium witness, source/target POS morphology and a compatible
 # independently documented nonanimate class for nouns. Do not
 # generalize to predicate classes if the source semantic inventory
 # itself is missing. No inferred reverse mappings or arbitrary cognates.
 cross_records=[];cross_counts=collections.Counter();cross_withheld=collections.Counter()
 for (sl,lemma,short),record in sorted(direct_index.items()):
  if short not in ("n","a") or (sl,lemma,short) not in cross_dictionary_edges:continue
  tl=record["target_language"];target=record["target_lemma"];pos="noun" if short=="n" else "adj"
  sk,tk=(sl,lemma,pos),(tl,target,pos)
  src_ids=identities.get(sk,set());tgt_ids=identities.get(tk,set())
  if sk in curated_nom or tk in curated_nom or len(src_ids)>1 or len(tgt_ids)>1:
   cross_withheld[sl+"/existing_or_ambiguous_identity"]+=1;continue
  if any((sl,i) in mapping_by_id or "_wnctx_" in i or "_wnobjctx_" in i for i in src_ids) or any("_wnctx_" in i or "_wnobjctx_" in i for i in tgt_ids):continue
  ss=wn_data[sl].get((lemma,short),set());ts=wn_data[tl].get((target,short),set())
  if ss and ts and not ss<=ts:
   cross_withheld[sl+"/contradicting_wordnet_inventory"]+=1;continue
  if not ss and not ts:
   cross_withheld[sl+"/no_independent_semantic_inventory"]+=1;continue
  # Complete DBnary source-sense coverage is independently extracted.
  # The untyped PanLex relation is corroboration, not evidence that
  # its original contributors were independent of Wiktionary.
  if not record.get("source_senses"):continue
  sc=existing_cells[sl,next(iter(src_ids)),pos] if src_ids else all_cells[sl].get((lemma,pos),{})
  tc=existing_cells[tl,next(iter(tgt_ids)),pos] if tgt_ids else all_cells[tl].get((target,pos),{})
  if not sc or not tc:
   cross_withheld[sl+"/missing_attested_paradigm"]+=1;continue
  shared=nominal_cell_compatibility(sc,tc,pos)
  if not shared:
   cross_withheld[sl+"/incompatible_feature_cells"]+=1;continue
  if pos=="noun":
   classes={noun_classes.get(x) for x in ss|ts}
   nonhuman={"artifact","food","plant","object","location","act","attribute","cognition","communication","event","feeling","motive","phenomenon","process","quantity","relation","shape","state","substance","time"}
   if len(classes)!=1 or not classes<=nonhuman:
    cross_withheld[sl+"/unverified_or_conflicting_semantic_class"]+=1;continue
   if (not ss or not ts) and {g for g,n in sc}!={g for g,n in tc}:
    cross_withheld[sl+"/unverified_gender_change"]+=1;continue
  else:
   # When a WordNet inventory is absent, require all four target
   # agreement cells uniquely attested, not a guessed adjective.
   if (not ss or not ts) and (len(tc)!=4 or any(len(v)!=1 for v in tc.values())):
    cross_withheld[sl+"/partial_adjective_without_independent_senses"]+=1;continue
  # Avoid admitting a mismatched citation lemma (e.g. source tagged as
  # a different inflection) even when some plural cell happens to fit.
  def valid_citation(lex,paradigm):
   candidates={s for (g,n),v in paradigm.items() if n=="sg" and (pos=="noun" or g=="m") for s in v}
   return not candidates or lex in candidates
  if not valid_citation(lemma,sc) or not valid_citation(target,tc):continue
  def cross_id(l,lex):
   return ("es_" if l=="es" else "pt_")+"dbnpan_"+digest((short+"|"+lex).encode())[:20]
  src=next(iter(src_ids)) if src_ids else cross_id(sl,lemma)
  tgt=next(iter(tgt_ids)) if tgt_ids else cross_id(tl,target)
  if not src_ids:emit_enriched(sl,src,lemma,pos,sc)
  if not tgt_ids:emit_enriched(tl,tgt,target,pos,tc)
  if not nominal_cell_compatibility(existing_cells[sl,src,pos],existing_cells[tl,tgt,pos],pos):continue
  row=(sl,src,tl,tgt,pos,pos,"-");kept.append(row);mapping_by_id[sl,src]=row
  identities[sk].add(src);identities[tk].add(tgt)
  ev={"source_language":sl,"source_id":src,"target_id":tgt,"source_lemma":lemma,"target_lemma":target,
      "shared_synsets":sorted(ss&ts),"source_documented_synsets":sorted(ss),"target_documented_synsets":sorted(ts),
      "direct_corroboration":record,"panlex_entry_witnesses":cross_dictionary_edges[sl,lemma,short],
      "shared_generation_cells":sorted(shared),"curated_context":"complete directional DBnary source senses and independent dictionary witness, no positive WordNet contradiction; independently attested morphology; UNREVIEWED"}
  # Only a positively documented source class may constrain a later
  # verb; lack of a WordNet source inventory never creates one.
  if pos=="noun" and ss and ts and ss==ts:ev["exact_abstract_class"]=next(iter(classes))
  evidence.append(ev);cross_records.append(ev);cross_counts[sl+"/"+pos]+=1
 morph_stats["complete_direct_cross_dictionary_alignment"]={"admitted":dict(cross_counts),"withheld":dict(cross_withheld)}
 # Human-role lexical identities are especially vulnerable to gender,
 # register and semantic narrowing. Admit only complete directional
 # dictionary coverage AND exact complete independently documented
 # person senses AND a pinned PanLex relation. Existing transfer is
 # never replaced. Target/source grammatical gender must be identical;
 # common-gender or competing paradigms remain outside this pass.
 human_role_rows=set();human_role_records=[];human_role_counts=collections.Counter();human_role_withheld=collections.Counter()
 for (sl,lemma,short),record in sorted(direct_index.items()):
  if short!="n" or (sl,lemma,short) not in cross_dictionary_edges:continue
  tl=record["target_language"];target=record["target_lemma"]
  ss=wn_data[sl].get((lemma,"n"),set());ts=wn_data[tl].get((target,"n"),set())
  if not ss or ss!=ts or any(noun_classes.get(x)!="person" for x in ss):continue
  if not record.get("source_senses"):continue
  sk,tk=(sl,lemma,"noun"),(tl,target,"noun")
  si,ti=identities.get(sk,set()),identities.get(tk,set())
  if sk in curated_nom or tk in curated_nom or len(si)>1 or len(ti)>1:continue
  if any("_wnctx_" in x or "_wnobjctx_" in x for x in si|ti):continue
  sc=existing_cells[sl,next(iter(si)),"noun"] if si else all_cells[sl].get((lemma,"noun"),{})
  tc=existing_cells[tl,next(iter(ti)),"noun"] if ti else all_cells[tl].get((target,"noun"),{})
  genders={g for g,n in sc};tg={g for g,n in tc}
  if len(genders)!=1 or genders!=tg:human_role_withheld[sl+"/gender"]+=1;continue
  gender=next(iter(genders))
  # Each lexical identity needs an unambiguous citation and plural
  # paradigm. Do not certify human denotations using partial cells.
  if set(sc)!={(gender,"sg"),(gender,"pl")} or set(tc)!=set(sc) or sc[gender,"sg"]!={lemma} or tc[gender,"sg"]!={target} or any(len(v)!=1 for v in list(sc.values())+list(tc.values())):
   human_role_withheld[sl+"/incomplete_paradigm"]+=1;continue
  def human_id(l,lex):
   return ("es_" if l=="es" else "pt_")+"wnhuman_"+digest((lex+"|"+"|".join(sorted(ss))).encode())[:20]
  src=next(iter(si)) if si else human_id(sl,lemma)
  tgt=next(iter(ti)) if ti else human_id(tl,target)
  existing=mapping_by_id.get((sl,src))
  if existing and (existing[2],existing[3],existing[4],existing[5])!=(tl,tgt,"noun","noun"):
   human_role_withheld[sl+"/existing_competing_transfer"]+=1;continue
  if not si:emit_enriched(sl,src,lemma,"noun",sc)
  if not ti:emit_enriched(tl,tgt,target,"noun",tc)
  if not nominal_cell_compatibility(existing_cells[sl,src,"noun"],existing_cells[tl,tgt,"noun"],"noun"):continue
  if not existing:
   row=(sl,src,tl,tgt,"noun","noun","-")
   kept.append(row);mapping_by_id[sl,src]=row
   identities[sk].add(src);identities[tk].add(tgt)
  row=(sl,src,tgt,gender)
  human_role_rows.add(row)
  ev={"source_language":sl,"source_id":src,"target_id":tgt,"source_lemma":lemma,"target_lemma":target,
      "shared_synsets":sorted(ss),"target_documented_synsets":sorted(ts),"exact_abstract_class":"person",
      "direct_corroboration":record,"panlex_entry_witnesses":cross_dictionary_edges[sl,lemma,short],
      "gender":gender,"scope":"complete directional human-role identity, same gender and attested paradigm; UNREVIEWED"}
  if not existing:evidence.append(ev)
  human_role_records.append(ev);human_role_counts[sl+("/certified_existing" if existing else "/new_map")]+=1
 morph_stats["qualified_human_role_alignment"]={"admitted":dict(human_role_counts),"withheld":dict(human_role_withheld)}
 # Lexicalized multiword nominal phrases. Preserve literal independently
 # attested gender/number cells from both UD training resources, plus
 # complete identical WordNet noun sense inventories. Single-word
 # destination identities are reused rather than duplicated. No guessed
 # plurals, translation of constituent words, or partial matches.
 mwe_records=[];mwe_counts=collections.Counter();mwe_withheld=collections.Counter()
 mwe_cells={l:collections.defaultdict(dict) for l in ("es","pt-BR")}
 mwe_sources={}
 # Independent synthetic extraction regressions. The test controls the
 # lexical inventory, not the frozen sentences or translation outputs.
 mwe_test=["1\tcasas\tcasa\tNOUN\t_\tGender=Fem|Number=Plur\t0\troot\t_\t_",
           "2\tde\tde\tADP\t_\t_\t3\tcase\t_\t_",
           "3\tcampo\tcampo\tNOUN\t_\tGender=Masc|Number=Sing\t1\tnmod\t_\t_"]
 assert ud_nominal_expressions(mwe_test,{"casa de campo"})=={("casa de campo","f","pl"):{"casas de campo"}}
 assert not ud_nominal_expressions(mwe_test,{"casa de mar"})
 assert not ud_nominal_expressions([*mwe_test,"4\tverde\tverde\tADJ\t_\tGender=Masc|Number=Sing\t3\tamod\t_\t_"],{"casa de campo"})
 assert not ud_nominal_expressions([mwe_test[0],mwe_test[1].replace("\t3\tcase\t","\t1\tcase\t"),mwe_test[2]],{"casa de campo"})
 for l,keys in (("es",("ud-es-train","ud-es-ancora-train")),("pt-BR",("ud-pt-train","ud-pt-porttinari-train"))):
  lexemes={lex for (lex,pos),ss in wn_data[l].items() if pos=="n" and 2<=len(lex.split())<=4 and
            all(x.isalpha() for x in lex.split()) and ss}
  observed=[]
  for k in keys:
   with (a.cache/k).open(encoding="utf-8") as f:observed.append(ud_nominal_expressions(f,lexemes))
  for lemma,g,n in sorted(observed[0].keys()&observed[1].keys()):
   vals=observed[0][lemma,g,n]
   if len(vals)==1 and vals==observed[1][lemma,g,n]:
    mwe_cells[l][lemma][g,n]=set(vals)
    mwe_sources[l,lemma,g,n]=keys
 # Restrict to nonhuman, nonanimal nominal concepts. Do not claim that
 # phrase recognition by itself licenses a predicate argument.
 mwe_classes={"artifact","food","plant","object","location","act","attribute","cognition",
  "communication","event","feeling","motive","phenomenon","process","quantity","relation","shape","state","substance","time"}
 inventories={l:{} for l in mwe_cells}
 # Existing IDs can represent only a curated subset of a lemma's
 # dictionary senses. Reuse only identities whose recorded mapping
 # witnesses already cover the complete lexical senses on both sides.
 mwe_certified=set()
 for ev in evidence:
  if not all(k in ev for k in ("source_lemma","target_lemma","source_language","source_id","target_id")):continue
  sl=ev["source_language"];tl="pt-BR" if sl=="es" else "es"
  ss=wn_data[sl].get((ev["source_lemma"],"n"),set())
  ts=wn_data[tl].get((ev["target_lemma"],"n"),set())
  if ss and ss==ts==set(ev.get("shared_synsets",[])):
   mwe_certified.update(((sl,ev["source_id"]),(tl,ev["target_id"])))
 mwe_index={l:collections.defaultdict(list) for l in mwe_cells}
 for l in mwe_cells:
  for (lang,lemma,pos),ids in sorted(identities.items()):
   if lang!=l or pos!="noun" or len(ids)!=1 or " " in lemma:continue
   ident=next(iter(ids))
   if any(x in ident for x in ("_wnctx_","_wnobjctx_","_wnanimal_","_wnhuman_")) or (l,ident) not in mwe_certified or (l,lemma,"noun") in curated_nom:continue
   ss=frozenset(wn_data[l].get((lemma,"n"),set()))
   cells=existing_cells[l,ident,"noun"]
   if not ss or not {noun_classes.get(s) for s in ss}<=mwe_classes or len({g for g,n in cells})!=1:continue
   if any(len(v)!=1 for v in cells.values()):continue
   inventories[l][lemma]=(ident,ss,cells)
  for lemma,cells in sorted(mwe_cells[l].items()):
   ss=frozenset(wn_data[l].get((lemma,"n"),set()))
   if not ss or not {noun_classes.get(s) for s in ss}<=mwe_classes or len({g for g,n in cells})!=1:continue
   # Only add a missing phrase identity. A known target with competing
   # senses or an existing form must not acquire another reading.
   if identities.get((l,lemma,"noun")) or (l,lemma,"noun") in curated_nom:continue
   if any(len(v)!=1 for v in cells.values()):continue
   ident=("es_" if l=="es" else "pt_")+"wnmwe_"+digest((lemma+"|"+"|".join(sorted(ss))).encode())[:20]
   inventories[l][lemma]=(ident,ss,cells)
  for lemma,(ident,ss,cells) in inventories[l].items():mwe_index[l][ss].append(lemma)
 for sl,tl in (("es","pt-BR"),("pt-BR","es")):
  for lemma,(src,ss,sc) in sorted(inventories[sl].items()):
   if (sl,src) in mapping_by_id:continue
   targets={}
   for target in sorted(mwe_index[tl][ss]):
    if " " not in lemma and " " not in target:continue
    tgt,ts,tc=inventories[tl][target]
    shared=nominal_cell_compatibility(sc,tc,"noun")
    if shared:targets[target]=(tgt,tc,shared)
   if len(targets)!=1:
    if targets:mwe_withheld[sl+"/multiple_exact_targets"]+=1
    continue
   target=next(iter(targets));tgt,tc,shared=targets[target]
   for l,lex,ident,cells in ((sl,lemma,src,sc),(tl,target,tgt,tc)):
    if " " not in lex:continue
    for (g,n),vals in sorted(cells.items()):
     for surface in sorted(vals):add(l,ident,"noun","-",n,g,"-",surface,"UD_independently_attested_nominal_expression")
    identities[l,lex,"noun"].add(ident)
   row=(sl,src,tl,tgt,"noun","noun","-");kept.append(row);mapping_by_id[sl,src]=row
   record={"source_language":sl,"source_id":src,"target_id":tgt,"source_lemma":lemma,"target_lemma":target,
      "shared_synsets":sorted(ss),"target_documented_synsets":sorted(ss),
      "source_expression_cells":[{"gender":g,"number":n,"surfaces":sorted(v),"sources":list(mwe_sources.get((sl,lemma,g,n),()))} for (g,n),v in sorted(sc.items())],
      "target_expression_cells":[{"gender":g,"number":n,"surfaces":sorted(v),"sources":list(mwe_sources.get((tl,target,g,n),()))} for (g,n),v in sorted(tc.items())],
      "shared_generation_cells":sorted(shared),"curated_context":"closed nominal expression, exact WordNet senses, independently attested literal cells; UNREVIEWED"}
   classes={noun_classes.get(s) for s in ss}
   if len(classes)==1:record["exact_abstract_class"]=next(iter(classes))
   evidence.append(record);mwe_records.append(record);mwe_counts[sl]+=1
 morph_stats["independent_nominal_expressions"]={"attested_lexemes":{l:len(v) for l,v in mwe_cells.items()},"admitted":dict(mwe_counts),"withheld":dict(mwe_withheld)}
 # Cross-lingual exact-sense argument witnesses. The two training
 # corpora need not use the same dictionary synonym. An independently
 # witnessed argument can license a mapped noun only when all three
 # noun inventories are exactly equal (not merely a shared synset).
 # No hypernym extrapolation, broad class matching or frequency ranking.
 sense_slot_nouns={l:collections.defaultdict(list) for l in ("es","pt-BR")}
 active_rows={(r[0],r[1]):r for r in kept}
 role_evidence={(ev["source_language"],ev["source_id"]):ev for ev in evidence if "source_lemma" in ev and "target_lemma" in ev}
 safe_slots={"artifact","food","plant","object","location","act","attribute","cognition","communication","event","feeling","motive","phenomenon","process","quantity","relation","shape","state","substance","time"}
 for sl,ns,tl,nt,sp,tp,_ in kept:
  if sp!="noun" or tp!="noun" or any(x in ns or x in nt for x in ("_wnctx_","_wnobjctx_","_wnanimal_","_wnhuman_")):continue
  ev=role_evidence.get((sl,ns))
  if not ev:continue
  ss=frozenset(wn_data[sl].get((ev["source_lemma"],"n"),set()))
  ts=frozenset(wn_data[tl].get((ev["target_lemma"],"n"),set()))
  if not ss or ss!=ts:continue
  classes={noun_classes.get(s) for s in ss}
  if not classes or not classes<=safe_slots:continue
  sense_slot_nouns[sl][ss].append((ns,nt))
 def sense_witnesses(lang,verb,role,pos):
  out=collections.defaultdict(list)
  nouns=ud_objects[lang][verb] if role=="obj" else ud_subjects[lang][verb,pos]
  for noun in sorted(nouns):
   ss=frozenset(wn_data[lang].get((noun,"n"),set()))
   if not ss or not {noun_classes.get(s) for s in ss}<=safe_slots:continue
   sources=ud_object_sources[lang,verb,noun] if role=="obj" else ud_subject_sources[lang,verb,pos,noun]
   if sources:out[ss].append({"lemma":noun,"sources":sorted(sources)})
  return out
 def exact_slot_pairs(sl,tl,verb,target,role,pos):
  left=sense_witnesses(sl,verb,role,pos);right=sense_witnesses(tl,target,role,pos)
  slots=[]
  for ss in sorted(left.keys()&right.keys(),key=lambda v:tuple(sorted(v))):
   for ns,nt in sorted(set(sense_slot_nouns[sl].get(ss,[]))):
    slots.append({"source_id":ns,"target_id":nt,"shared_synsets":sorted(ss),
      "source_witnesses":left[ss],"target_witnesses":right[ss]})
  return slots
 # Existing exact-sense predicate mappings may gain independently
 # witnessed object slots, but contextual or curated predicates are
 # not expanded. Preserve all earlier slots and selection contracts.
 slot_records=[];slot_counts=collections.Counter();updated=[]
 for row in kept:
  sl,src,tl,tgt,sp,tp,objects=row
  ev=role_evidence.get((sl,src))
  if sp==tp=="vt" and src[3:].startswith("framet_") and "udctx_" not in src and ev:
   verb,target=ev["source_lemma"],ev["target_lemma"]
   ss=wn_data[sl].get((verb,"v"),set());ts=wn_data[tl].get((target,"v"),set())
   if ss and ss==ts and ss<=possible_vt:
    slots=exact_slot_pairs(sl,tl,verb,target,"obj","vt")
    prior=set(objects.split(",")) if objects!="-" else set()
    additions={q["source_id"][3:] for q in slots}-prior
    if additions:
     row=(sl,src,tl,tgt,sp,tp,",".join(sorted(prior|additions)))
     slot_records.append({"direction":sl,"source_verb":verb,"target_verb":target,"source_id":src,
       "target_id":tgt,"role":"obj","scope":"existing exact predicate; added exact-sense witnessed slots",
       "slots":[q for q in slots if q["source_id"][3:] in additions]})
     slot_counts[sl+"/expanded_object_slots"]+=len(additions)
  updated.append(row)
 kept=updated
 # Recover missing predicate identities with complete equivalent
 # verb senses, positive independent valency, exact-sense object slots
 # and independently attested compatible finite cells. Existing
 # target identities are not duplicated or overwritten.
 slot_verb_forms={l:collections.defaultdict(dict) for l in ("es","pt-BR")}
 slot_verb_index={l:collections.defaultdict(set) for l in slot_verb_forms}
 occupied_verb_lemmas={l:set() for l in slot_verb_forms}
 for (l,ident),(lemma,pos) in specs.items():
  if pos.startswith("v"):occupied_verb_lemmas[l].add(lemma.casefold())
 for sl,src,tl,tgt,sp,tp,_ in kept:
  ev=role_evidence.get((sl,src))
  if sp.startswith("v") and ev:
   occupied_verb_lemmas[sl].add(ev["source_lemma"].casefold())
   occupied_verb_lemmas[tl].add(ev["target_lemma"].casefold())
 for l in slot_verb_forms:
  for (lemma,person,number,tense),values in verb_forms[l].items():
   ss=frozenset(wn_data[l].get((lemma,"v"),set()))
   if lemma in occupied_verb_lemmas[l] or lemma not in ud_objects[l] or not ss or not ss<=possible_vt:continue
   slot_verb_forms[l][lemma][person,number,tense]=values
   slot_verb_index[l][ss].add(lemma)
 slot_choices={};slot_withheld=collections.Counter()
 for sl,tl in (("es","pt-BR"),("pt-BR","es")):
  for lemma,forms in sorted(slot_verb_forms[sl].items()):
   ss=frozenset(wn_data[sl][lemma,"v"])
   candidates={}
   for target in sorted(slot_verb_index[tl].get(ss,set())):
    other=slot_verb_forms[tl][target]
    # Require at least one common usable finite feature tuple, not
    # an unrelated complete paradigm or an infinitive alone.
    if not any(len(forms[k])==len(other[k])==1 and k[2] in {"present","past","imperfect","future","conditional"} for k in forms.keys()&other.keys()):continue
    slots=exact_slot_pairs(sl,tl,lemma,target,"obj","vt")
    if slots:candidates[target]=slots
   target,corroborated=corroborated_target(sorted(candidates),corroboration(sl,lemma,"v"))
   if target is None:
    slot_withheld[sl+("/ambiguous_targets" if candidates else "/no_exact_slot")]+=1;continue
   slot_choices[sl,lemma]=(tl,target,candidates[target],ss,corroborated)
 # A target-side identity must remain unique even when the opposite
 # direction is unavailable. Reject conflicting lemma-level choices.
 incoming_lemmas=collections.defaultdict(set)
 for (sl,lemma),(tl,target,slots,ss,corroborated) in slot_choices.items():
  incoming_lemmas[tl,target].add(lemma)
 for (sl,lemma),(tl,target,slots,ss,corroborated) in sorted(slot_choices.items()):
  if len(incoming_lemmas[tl,target])!=1 or (tl,target) in slot_choices and slot_choices[tl,target][1]!=lemma:
   slot_withheld[sl+"/competing_target_identity"]+=1;continue
  pair=(lemma,target) if sl=="es" else (target,lemma)
  def slot_id(lang):
   return ("es_" if lang=="es" else "pt_")+"framet_synslot_"+digest("|".join(pair).encode())[:20]
  src,tgt=slot_id(sl),slot_id(tl)
  for lang,lex,ident in ((sl,lemma,src),(tl,target,tgt)):
   for (person,number,tense),values in sorted(slot_verb_forms[lang][lex].items()):
    for surface in sorted(values):
     origin="PortiLexicon-UD_exact_sense_slot" if lang=="pt-BR" else "UniMorph_historical_exact_sense_slot" if (lex,person,number,tense) in historical_cells else "UniMorph_exact_sense_slot"
     add(lang,ident,"vt",person,number,"-",tense,surface,origin)
   add(lang,ident,"vt","-","-","-","infinitive",lex,"WordNet_attested_infinitive_lemma")
  objects=",".join(sorted({q["source_id"][3:] for q in slots}))
  row=(sl,src,tl,tgt,"vt","vt",objects)
  kept.append(row);mapping_by_id[sl,src]=row
  ev={"source_language":sl,"source_id":src,"target_id":tgt,"source_lemma":lemma,"target_lemma":target,
      "shared_synsets":sorted(ss),"target_documented_synsets":sorted(ss),
      "evidence":"exact complete verb senses and generic frame 8; independent bilingual exact-sense object witnesses; UNREVIEWED"}
  if corroborated:ev["direct_corroboration"]=corroboration(sl,lemma,"v")
  evidence.append(ev);predicate_evidence[sl,src]=ev
  slot_records.append({"direction":sl,"source_verb":lemma,"target_verb":target,"source_id":src,
     "target_id":tgt,"role":"obj","scope":"new exact-sense predicate and independently witnessed object slots","slots":slots})
  slot_counts[sl+"/new_predicates"]+=1
  slot_counts[sl+"/new_predicate_slots"]+=len(slots)
 morph_stats["exact_sense_argument_alignment"]={"admitted":dict(slot_counts),"withheld":dict(slot_withheld)}
 # Predicate-scoped adverb inventory: independent postverbal advmod
 # witnesses in the two languages, exact complete WordNet adverb
 # inventories and the existing directional predicate transfer. No
 # derived -mente spellings, unknown focus, or unrestricted adjuncts.
 adverb_observed={l:collections.defaultdict(set) for l in ("es","pt-BR")}
 adverb_sources=collections.defaultdict(set)
 for l,key in (("es","ud-es-train"),("es","ud-es-ancora-train"),("pt-BR","ud-pt-train"),("pt-BR","ud-pt-porttinari-train")):
  with (a.cache/key).open(encoding="utf-8") as source:adverbs=ud_postverbal_adverb_annotations(source)
  for verb,values in adverbs.items():
   adverb_observed[l][verb].update(values)
   for adv in values:adverb_sources[l,verb,adv].add(key)
 assert ud_postverbal_adverb_annotations(["1\tleio\tler\tVERB\t_\tVerbForm=Fin\t0\troot\t_\t_","2\tlentamente\tlentamente\tADV\t_\t_\t1\tadvmod\t_\t_"])=={"ler":{"lentamente"}}
 assert not ud_postverbal_adverb_annotations(["1\tlentamente\tlentamente\tADV\t_\t_\t2\tadvmod\t_\t_","2\tleio\tler\tVERB\t_\tVerbForm=Fin\t0\troot\t_\t_"])
 pred_records={(ev["source_language"],ev["source_id"]):ev for ev in evidence if "source_lemma" in ev and "target_lemma" in ev}
 occupied_adv={l:{r[7] for r in formset if r[0]==l and r[2]=="adv"} for l in adverb_observed}
 scoped_adv_rows=set();scoped_adv_evidence=[];adv_counts=collections.Counter()
 for sl,src,tl,tgt,sp,tp,_ in kept:
  if sp not in ("vi","vt") or sp!=tp or "udctx_" in src:continue
  ev=pred_records.get((sl,src))
  if not ev:continue
  verb,target_verb=ev["source_lemma"],ev["target_lemma"]
  for adv in sorted(adverb_observed[sl][verb]):
   if adv in occupied_adv[sl]:continue
   ss=wn_data[sl].get((adv,"r"),set())
   if not ss:continue
   targets=[other for other in sorted(adverb_observed[tl][target_verb])
       if other not in occupied_adv[tl] and wn_data[tl].get((other,"r"),set())==ss]
   if len(targets)!=1:continue
   other=targets[0]
   pair=(adv,other) if sl=="es" else (other,adv)
   ident="advctx_"+digest("|".join(pair).encode())[:20]
   add(sl,ident,"adv","-","-","-","-",adv,"UD_attested_postverbal_adverb")
   add(tl,ident,"adv","-","-","-","-",other,"UD_attested_postverbal_adverb")
   row=(sl,ident,src,tgt)
   if row in scoped_adv_rows:continue
   scoped_adv_rows.add(row)
   scoped_adv_evidence.append({"row":list(row),"source_adverb":adv,"target_adverb":other,
      "source_verb":verb,"target_verb":target_verb,"shared_synsets":sorted(ss),
      "source_corpora":sorted(adverb_sources[sl,verb,adv]),
      "target_corpora":sorted(adverb_sources[tl,target_verb,other]),
      "quality":"UNREVIEWED","scope":"postverbal affirmative finite event adjunct"})
   adv_counts[sl]+=1
 morph_stats["independent_postverbal_adverb_frames"]=dict(adv_counts)
 # Broad directional nominal inventory. A unique typed Apertium
 # relation selects an independently documented full source-sense cover.
 # Different target inventories are allowed only if they include EVERY
 # source sense. A positive conflicting complete DBnary entry vetoes.
 # A missing WordNet inventory is handled separately: require complete
 # DBnary source coverage and a second dictionary, with no class guessing.
 # Use the existing native source identities and immutable forms whenever
 # possible; only introduce unmapped lexemes and attested missing cells.
 nominal_inventory_records=[];nominal_inventory_funnel=collections.Counter()
 inventory_ids=collections.defaultdict(set);inventory_cells=collections.defaultdict(lambda:collections.defaultdict(set))
 occupied_surfaces=collections.defaultdict(set);inventory_maps={(r[0],r[1]):r for r in kept}
 for l,i,pos,p,n,g,t,surface in formset:
  if pos in {"noun","adj"}:
   inventory_cells[l,i,pos][g,n].add(surface);occupied_surfaces[l,pos,surface].add(i)
 for ev in evidence:
  row=inventory_maps.get((ev["source_language"],ev["source_id"]))
  if not row or row[4] not in {"noun","adj"} or "source_lemma" not in ev:continue
  inventory_ids[row[0],ev["source_lemma"].casefold(),row[4]].add(row[1])
  inventory_ids[row[2],ev["target_lemma"].casefold(),row[5]].add(row[3])
 inventory_paradigms={l:collections.defaultdict(dict) for l in ("es","pt-BR")}
 inventory_origins={}
 for l in inventory_paradigms:
  # Existing attested nominal cells, including previously added UD
  # cells, retain precedence. The pinned finite-state morphological
  # dictionary supplies literal feature paths, not predicted endings.
  for (lex,pos),cells in all_cells[l].items():
   for (g,n),values in cells.items():
    if len(values)==1:inventory_paradigms[l][lex,pos][g,n]=set(values)
  for (lex,pos,g,n),(surface,witnesses) in sorted(ap_morph[l]["nominal"].items()):
   prior=all_cells[l].get((lex,pos),{}).get((g,n),set())
   if prior:continue
   # Spanish dictionary paths are standard-form attestations; Brazilian
   # paths require a positive independent local corpus/morphology witness.
   if l=="pt-BR" and (l,lex,pos,g,n) not in ud_nominal_support:continue
   if l=="pt-BR" and ud_nominal_support[l,lex,pos,g,n][0]!=surface:continue
   inventory_paradigms[l][lex,pos][g,n]={surface}
   inventory_origins[l,lex,pos,g,n]=witnesses
 def inventory_id(l,lex,pos):
  return ("es_" if l=="es" else "pt_")+"inventory_"+digest((pos+"|"+lex).encode())[:20]
 def inventory_citation(lex,pos,cells):
  citation={s for (g,n),v in cells.items() if n=="sg" and (pos=="noun" or g=="m") for s in v}
  return not citation or lex in citation
 def inventory_paradigm(l,lex,pos,ids):
  if ids:return inventory_cells[l,next(iter(ids)),pos]
  return inventory_paradigms[l].get((lex,pos),{})
 def inventory_emit(l,lex,pos,ident,cells):
  if (l,ident,pos) in inventory_cells and inventory_cells[l,ident,pos]:return
  for (g,n),values in sorted(cells.items()):
   for surface in sorted(values):
    witnesses=inventory_origins.get((l,lex,pos,g,n))
    if witnesses:origin="Apertium_literal_nominal_path"
    elif l=="pt-BR":origin="PortiLexicon_attested_inventory"
    elif surface in nom_forms["es"].get((lex,pos,g,n),set()):origin=noun_origin(l,lex,g,n,"UniMorph_attested_inventory") if pos=="noun" else "UniMorph_attested_inventory"
    elif surface in historical_nom.get((lex,pos,g,n),set()):origin="UniMorph_historical_attested_inventory"
    else:origin="UD_independently_corroborated_inventory"
    add(l,ident,pos,"-",n,g,"-",surface,origin)
    inventory_cells[l,ident,pos][g,n].add(surface)
    occupied_surfaces[l,pos,surface].add(ident)
 def inventory_conflict(l,pos,ident,cells):
  return any(occupied_surfaces[l,pos,surface]-{ident} for values in cells.values() for surface in values)
 inventory_candidates={}
 for (sl,lex,short),targets in sorted(lexical_apertium.items()):
  other=next(iter(targets))
  inventory_candidates[sl,lex,short]=(other,{"apertium_main_section_entries":sorted(targets[other]),"locale":"pt-BR"})
 for (sl,lex,short),record in sorted(direct_index.items()):
  if short not in {"n","a"} or not record.get("source_senses") or (sl,lex,short) not in cross_dictionary_edges:continue
  other=record["target_lemma"];key=(sl,lex,short)
  if key in inventory_candidates and inventory_candidates[key][0]!=other:
   inventory_candidates.pop(key);nominal_inventory_funnel[sl+"/dictionary_conflict"]+=1;continue
  inventory_candidates.setdefault(key,(other,{"cross_dictionary_witnesses":cross_dictionary_edges[key]}))
 nonhuman_inventory={"artifact","food","plant","object","location","act","attribute","cognition","communication","event","feeling","motive","phenomenon","process","quantity","relation","shape","state","substance","time"}
 for (sl,lex,short),(other,dictionary) in sorted(inventory_candidates.items()):
  tl="pt-BR" if sl=="es" else "es";pos="noun" if short=="n" else "adj"
  nominal_inventory_funnel[sl+"/"+pos+"/considered"]+=1
  sk,tk=(sl,lex,pos),(tl,other,pos)
  si,ti=inventory_ids[sk],inventory_ids[tk]
  if sk in curated_nom or tk in curated_nom or len(si)>1 or len(ti)>1 or any((sl,i) in inventory_maps for i in si):
   nominal_inventory_funnel[sl+"/"+pos+"/existing_identity"]+=1;continue
  if any("_wnctx_" in i or "_wnobjctx_" in i for i in si|ti):continue
  ss=set(wn_data[sl].get((lex,short),set()));ts=set(wn_data[tl].get((other,short),set()))
  direct=direct_index.get((sl,lex,short))
  if direct and direct["target_lemma"]!=other:
   nominal_inventory_funnel[sl+"/"+pos+"/dictionary_conflict"]+=1;continue
  complete_direct=bool(direct and direct.get("source_senses") and (sl,lex,short) in cross_dictionary_edges)
  if ss and ts:
   if not ss<=ts:
    nominal_inventory_funnel[sl+"/"+pos+"/incomplete_sense_cover"]+=1;continue
  elif not complete_direct or not (ss or ts):
   nominal_inventory_funnel[sl+"/"+pos+"/missing_independent_senses"]+=1;continue
  sc=inventory_paradigm(sl,lex,pos,si);tc=inventory_paradigm(tl,other,pos,ti)
  if not sc or not tc or not inventory_citation(lex,pos,sc) or not inventory_citation(other,pos,tc):
   nominal_inventory_funnel[sl+"/"+pos+"/missing_morphology"]+=1;continue
  shared=nominal_cell_compatibility(sc,tc,pos)
  if not shared:nominal_inventory_funnel[sl+"/"+pos+"/incompatible_cells"]+=1;continue
  classes={noun_classes.get(s) for s in ss|ts}
  if pos=="noun":
   if not classes or not classes<=nonhuman_inventory:
    nominal_inventory_funnel[sl+"/"+pos+"/semantic_gender_unresolved"]+=1;continue
   if (not ss or not ts) and {g for g,n in sc}!={g for g,n in tc}:continue
  elif (not ss or not ts) and (len(tc)!=4 or any(len(v)!=1 for v in tc.values())):continue
  src=next(iter(si)) if si else inventory_id(sl,lex,pos);tgt=next(iter(ti)) if ti else inventory_id(tl,other,pos)
  if (not si and inventory_conflict(sl,pos,src,sc)) or (not ti and inventory_conflict(tl,pos,tgt,tc)):
   nominal_inventory_funnel[sl+"/"+pos+"/competing_surface_identity"]+=1;continue
  inventory_emit(sl,lex,pos,src,sc);inventory_emit(tl,other,pos,tgt,tc)
  row=(sl,src,tl,tgt,pos,pos,"-")
  kept.append(row);inventory_maps[sl,src]=row;si.add(src);ti.add(tgt)
  ev={"source_language":sl,"source_id":src,"target_id":tgt,"source_lemma":lex,"target_lemma":other,
      "shared_synsets":sorted(ss&ts),"source_documented_synsets":sorted(ss),"target_documented_synsets":sorted(ts),
      "dictionary":dictionary,"direct_corroboration":direct,"shared_generation_cells":sorted(shared),
      "morphological_paths":[{"language":l,"lemma":word,"cell":[g,n],"apertium_rows":inventory_origins[l,word,pos,g,n]} for l,word,cells in ((sl,lex,sc),(tl,other,tc)) for g,n in sorted(cells) if (l,word,pos,g,n) in inventory_origins],
      "scope":"complete directional documented lexical sense cover; unique explicit dictionary edge and attested nominal cells; UNREVIEWED"}
  if pos=="noun" and ss and ts and len(classes)==1:ev["exact_abstract_class"]=next(iter(classes))
  evidence.append(ev);nominal_inventory_records.append(ev)
  nominal_inventory_funnel[sl+"/"+pos+"/admitted"]+=1
 # Only run the new source on previously unadmitted identities. The
 # first pass above is unchanged and wins all existing lexical claims.
 with (a.cache/"ownpt-current-wordsenses").open(encoding="utf-8") as source:ownpt_new=ownpt_supplement(source)
 assert len(ownpt_new)>10000 and "00167385-v" in ownpt_new.get(("abalar","v"),set())
 assert ownpt_supplement(["own-pt:wordsense-00167385-v-1 a owns:WordSense ;",'    rdfs:label "abalar"@pt ;'])=={("abalar","v"):{"00167385-v"}}
 def supplemental_senses(l,lex,pos):
  old=set(wn_data[l].get((lex,pos),()))
  return old|ownpt_new.get((lex,pos),set()) if l=="pt-BR" else old
 ownpt_recovered=[];ownpt_counts=collections.Counter()
 for (sl,lex,short),(other,dictionary) in sorted(inventory_candidates.items()):
  tl="pt-BR" if sl=="es" else "es";pos="noun" if short=="n" else "adj"
  ownpt_counts[sl+"/"+pos+"/considered"]+=1
  sk,tk=(sl,lex,pos),(tl,other,pos)
  si,ti=inventory_ids[sk],inventory_ids[tk]
  if sk in curated_nom or tk in curated_nom or len(si)>1 or len(ti)>1 or any((sl,i) in inventory_maps for i in si):
   ownpt_counts[sl+"/"+pos+"/existing_identity"]+=1;continue
  if any("_wnctx_" in i or "_wnobjctx_" in i for i in si|ti):continue
  ss=set(wn_data[sl].get((lex,short),set()));ts=set(wn_data[tl].get((other,short),set()))
  old_s,old_t=ss,ts
  ss=supplemental_senses(sl,lex,short);ts=supplemental_senses(tl,other,short)
  if not ss or not ss<=ts or (ss==old_s and ts==old_t) or (old_s and old_t and old_s<=old_t):continue
  # Do not add a second lexical reading to an existing source or reuse
  # a narrower target identity; new lexical evidence is additive.
  if si or ti:continue
  direct=direct_index.get((sl,lex,short))
  if direct and direct["target_lemma"]!=other:
   ownpt_counts[sl+"/"+pos+"/dictionary_conflict"]+=1;continue
  complete_direct=bool(direct and direct.get("source_senses") and (sl,lex,short) in cross_dictionary_edges)
  if ss and ts:
   if not ss<=ts:
    ownpt_counts[sl+"/"+pos+"/incomplete_sense_cover"]+=1;continue
  elif not complete_direct or not (ss or ts):
   ownpt_counts[sl+"/"+pos+"/missing_independent_senses"]+=1;continue
  sc=inventory_paradigm(sl,lex,pos,si);tc=inventory_paradigm(tl,other,pos,ti)
  if not sc or not tc or not inventory_citation(lex,pos,sc) or not inventory_citation(other,pos,tc):
   ownpt_counts[sl+"/"+pos+"/missing_morphology"]+=1;continue
  shared=nominal_cell_compatibility(sc,tc,pos)
  if not shared:ownpt_counts[sl+"/"+pos+"/incompatible_cells"]+=1;continue
  classes={noun_classes.get(s) for s in ss|ts}
  if pos=="noun":
   if not classes or not classes<=nonhuman_inventory:
    ownpt_counts[sl+"/"+pos+"/semantic_gender_unresolved"]+=1;continue
   if (not ss or not ts) and {g for g,n in sc}!={g for g,n in tc}:continue
  elif (not ss or not ts) and (len(tc)!=4 or any(len(v)!=1 for v in tc.values())):continue
  src=next(iter(si)) if si else inventory_id(sl,lex,pos);tgt=next(iter(ti)) if ti else inventory_id(tl,other,pos)
  if (not si and inventory_conflict(sl,pos,src,sc)) or (not ti and inventory_conflict(tl,pos,tgt,tc)):
   ownpt_counts[sl+"/"+pos+"/competing_surface_identity"]+=1;continue
  inventory_emit(sl,lex,pos,src,sc);inventory_emit(tl,other,pos,tgt,tc)
  row=(sl,src,tl,tgt,pos,pos,"-")
  kept.append(row);inventory_maps[sl,src]=row;si.add(src);ti.add(tgt)
  ev={"source_language":sl,"source_id":src,"target_id":tgt,"source_lemma":lex,"target_lemma":other,
      "shared_synsets":sorted(ss&ts),"source_documented_synsets":sorted(ss),"target_documented_synsets":sorted(ts),
      "dictionary":dictionary,"direct_corroboration":direct,"shared_generation_cells":sorted(shared),
      "morphological_paths":[{"language":l,"lemma":word,"cell":[g,n],"apertium_rows":inventory_origins[l,word,pos,g,n]} for l,word,cells in ((sl,lex,sc),(tl,other,tc)) for g,n in sorted(cells) if (l,word,pos,g,n) in inventory_origins],
      "scope":"additive pinned OWN-PT full documented directional sense cover; unique explicit dictionary edge and attested nominal cells; UNREVIEWED"}
  if pos=="noun" and ss and ts and len(classes)==1:ev["exact_abstract_class"]=next(iter(classes))
  evidence.append(ev);nominal_inventory_records.append(ev);ownpt_recovered.append(ev)
  ownpt_counts[sl+"/"+pos+"/admitted"]+=1
 morph_stats["ownpt_supplement"]={"literal_lemma_pos":len(ownpt_new),"nominal_admission":dict(ownpt_counts)}
 morph_stats["directional_nominal_inventory"]=dict(nominal_inventory_funnel)
 # Reopen rejected polysemous lexemes through a typed directional
 # sense partition. Each admitted interpretation covers every source
 # sense of ONE class; the target has a single documented class.
 # Competing source classes remain explicit, including those without
 # any available translation. Such readings can ONLY fill an object
 # role that positively licenses the class and excludes every competitor.
 contextual_inventory=[];context_inventory_counts=collections.Counter()
 context_lexical_keys=set(contextual_apertium)|{k for k in relation_index if k[2]=="n"}
 for sl,lex,short in sorted(context_lexical_keys):
  tl="pt-BR" if sl=="es" else "es";sk=(sl,lex,"noun")
  if sk in curated_nom or inventory_ids[sk]:continue
  ss=set(wn_data[sl].get((lex,"n"),set()))
  groups=collections.defaultdict(set)
  for syn in ss:groups[noun_classes.get(syn)].add(syn)
  if len(groups)<2 or not set(groups)<=nonhuman_inventory:continue
  sc=inventory_paradigms[sl].get((lex,"noun"),{})
  if not sc or len({g for g,n in sc})!=1 or not inventory_citation(lex,"noun",sc):continue
  # A new contextual lattice may add multiple analyses of a previously
  # unknown spelling, never a competitor to any admitted earlier noun.
  if any(occupied_surfaces[sl,"noun",surface] for values in sc.values() for surface in values):continue
  ap=contextual_apertium.get((sl,lex,short),{})
  db=relation_index.get((sl,lex,short),{}).get("targets",{})
  direct=direct_index.get((sl,lex,short))
  targets=set(ap)|set(db)
  if direct:targets.add(direct["target_lemma"])
  plans=[]
  for cls,senses in sorted(groups.items()):
   viable=[]
   for other in sorted(targets):
    tk=(tl,other,"noun")
    if tk in curated_nom or len(inventory_ids[tk])>1:continue
    ts=set(wn_data[tl].get((other,"n"),set()))
    if not senses<=ts or {noun_classes.get(s) for s in ts}!={cls}:continue
    ti=inventory_ids[tk];tgt=next(iter(ti)) if ti else inventory_id(tl,other,"noun")
    if "_wnctx_" in tgt or "_wnobjctx_" in tgt:continue
    tc=inventory_paradigm(tl,other,"noun",ti)
    if not tc or not inventory_citation(other,"noun",tc) or not nominal_cell_compatibility(sc,tc,"noun"):continue
    if not ti and inventory_conflict(tl,"noun",tgt,tc):continue
    # Existing target identities need their own documented full
    # monodomain sense coverage, not a scoped alternative.
    if ti:
     reverse=next((e for e in evidence if e.get("source_language")==tl and e.get("source_id")==tgt),None)
     if reverse and set(reverse.get("shared_synsets",[]))!=ts:continue
    viable.append((other,tgt,tc,ts))
   if len(viable)!=1:
    context_inventory_counts[sl+"/ambiguous_or_missing_partition"]+=1;continue
   plans.append((cls,senses,*viable[0]))
  if not plans:continue
  # Keep all these readings scoped, including when every class has a
  # lexical target. This does not change the existing standalone NP
  # ambiguity contract, and no class inference from frequency is made.
  for cls,senses,other,tgt,tc,ts in plans:
   src=("es_" if sl=="es" else "pt_")+"wnctx_"+digest((lex+"|"+cls+"|"+"|".join(sorted(senses))).encode())[:20]
   if inventory_conflict(tl,"noun",tgt,tc):continue
   inventory_emit(sl,lex,"noun",src,sc);inventory_emit(tl,other,"noun",tgt,tc)
   row=(sl,src,tl,tgt,"noun","noun","-")
   kept.append(row);inventory_maps[sl,src]=row;inventory_ids[sk].add(src);inventory_ids[tl,other,"noun"].add(tgt)
   competitors=sorted(set(groups)-{cls})
   scoped_context_rows.append((sl,src,cls,",".join(competitors)))
   ev={"source_language":sl,"source_id":src,"target_id":tgt,"source_lemma":lex,"target_lemma":other,
      "shared_synsets":sorted(senses),"complete_source_synsets":sorted(ss),"target_documented_synsets":sorted(ts),
      "scoped_context_class":cls,"competing_context_classes":competitors,"abstract_context":True,
      "dictionary":{"apertium_main_section_entries":sorted(ap.get(other,set())),"dbnary_entry_witnesses":db.get(other,[])},
      "scope":"complete class-specific source sense cover under exclusive predicate role; other classes remain blocked; UNREVIEWED"}
   evidence.append(ev);contextual_inventory.append(ev);context_inventory_counts[sl+"/admitted"]+=1
 morph_stats["contextual_directional_inventory"]=dict(context_inventory_counts)
 # Recover attested feature cells of established lexical identities.
 # A complete nominal paradigm is a set of independent gender/number
 # cells, not an inferred suffix pattern. Fill a cell only if the
 # same directional mapping can realize the corresponding target
 # number/agreement and neither side has a competing runtime identity.
 inventory_morph_records=[];inventory_morph_counts=collections.Counter()
 inverse_inventory=collections.defaultdict(set)
 for (l,lex,pos),ids in inventory_ids.items():
  for ident in ids:inverse_inventory[l,ident,pos].add(lex)
 def proposed_nominal_cells(l,lex,pos,ident):
  current=inventory_cells[l,ident,pos]
  proposed={k:set(v) for k,v in current.items()}
  if len(inventory_ids[l,lex,pos])!=1 or len(inverse_inventory[l,ident,pos])!=1:return proposed
  if "_wnctx_" in ident or "_wnobjctx_" in ident:return proposed
  genders={g for g,n in current}
  for (g,n),values in inventory_paradigms[l].get((lex,pos),{}).items():
   if (g,n) in current or len(values)!=1:continue
   if pos=="noun" and genders!={g}:continue
   if inventory_conflict(l,pos,ident,{(g,n):values}):continue
   proposed[g,n]=values
  return proposed
 nominal_morph_plan={}
 for (l,ident,pos),lexemes in sorted(inverse_inventory.items()):
  if len(lexemes)!=1:continue
  lex=next(iter(lexemes));nominal_morph_plan[l,ident,pos]=(lex,proposed_nominal_cells(l,lex,pos,ident))
 wanted_nominal_cells=collections.defaultdict(set)
 for sl,src,tl,tgt,sp,tp,_ in kept:
  if sp!=tp or sp not in {"noun","adj"}:continue
  left=nominal_morph_plan.get((sl,src,sp));right=nominal_morph_plan.get((tl,tgt,tp))
  if not left or not right:continue
  sc,tc=left[1],right[1]
  if sp=="noun":
   if len({g for g,n in sc})!=1 or len({g for g,n in tc})!=1:continue
   for n in nominal_cell_compatibility(sc,tc,sp):
    wanted_nominal_cells[sl,src,sp].update(k for k in sc if k[1]==n)
    wanted_nominal_cells[tl,tgt,tp].update(k for k in tc if k[1]==n)
  else:
   for key in nominal_cell_compatibility(sc,tc,sp):
    wanted_nominal_cells[sl,src,sp].add(key);wanted_nominal_cells[tl,tgt,tp].add(key)
 # Resolve conflicts across proposals before materializing any cell.
 # Iteration order must never decide between two new lexical identities.
 nominal_claims=collections.defaultdict(set)
 for (l,ident,pos),keys in sorted(wanted_nominal_cells.items()):
  lex,proposed=nominal_morph_plan[l,ident,pos]
  for g,n in sorted(keys):
   if (g,n) in inventory_cells[l,ident,pos]:continue
   for surface in proposed[g,n]:nominal_claims[l,pos,surface].add(ident)
 for (l,ident,pos),keys in sorted(wanted_nominal_cells.items()):
  lex,proposed=nominal_morph_plan[l,ident,pos]
  for g,n in sorted(keys):
   if (g,n) in inventory_cells[l,ident,pos]:continue
   values=proposed[g,n]
   if len(values)!=1:continue
   surface=next(iter(values))
   if len(nominal_claims[l,pos,surface])!=1 or inventory_conflict(l,pos,ident,{(g,n):values}):continue
   ap_witness=inventory_origins.get((l,lex,pos,g,n))
   if ap_witness:origin="Apertium_literal_existing_nominal_cell"
   elif l=="pt-BR" and surface in pt_nom.get((lex,pos,g,n),set()):origin="PortiLexicon_existing_nominal_cell"
   elif l=="es" and surface in nom_forms["es"].get((lex,pos,g,n),set()):origin=noun_origin(l,lex,g,n,"UniMorph_existing_nominal_cell") if pos=="noun" else "UniMorph_existing_nominal_cell"
   elif l=="es" and surface in historical_nom.get((lex,pos,g,n),set()):origin="UniMorph_historical_existing_nominal_cell"
   elif (l,lex,pos,g,n) in ud_nominal_support and ud_nominal_support[l,lex,pos,g,n][0]==surface:origin="UD_corroborated_existing_nominal_cell"
   else:continue
   add(l,ident,pos,"-",n,g,"-",surface,origin)
   inventory_cells[l,ident,pos][g,n].add(surface);occupied_surfaces[l,pos,surface].add(ident)
   inventory_morph_records.append({"language":l,"identity":ident,"lemma":lex,"pos":pos,"gender":g,"number":n,
     "surface":surface,"origin":origin,"apertium_rows":ap_witness or [],"scope":"missing attested agreement cell of established lexical identity"})
   inventory_morph_counts[l+"/"+pos]+=1
 morph_stats["complete_nominal_inventory_cells"]=dict(inventory_morph_counts)
 # Directional dependency-frame graph. Join lexical and grammatical
 # evidence AFTER all nominal resources have been compiled; earlier
 # passes required the same literal argument lemma in both languages
 # and yielded an empty subject-frame inventory. Keep the pre-existing
 # mappings, and use complete documented lexical transfer with
 # independently witnessed source/target argument roles. The narrower
 # semantic family mechanism does not invent noun or verb translations.
 role_parents,role_children=wordnet_immediate_hypernyms(a.cache/"princeton-wn30")
 fixture_p={"a":{"h"},"b":{"h"},"c":{"h"}}
 fixture_c={"h":{"a","b","c"}}
 fixture_s={frozenset({"a"}):[{"lemma":"A"}],frozenset({"b"}):[{"lemma":"B"}]}
 fixture_t={frozenset({"b"}):[{"lemma":"B"}],frozenset({"c"}):[{"lemma":"C"}]}
 fixture_edges=[(frozenset({"a"}),"sa","ta"),(frozenset({"b"}),"sb","tb"),(frozenset({"a","b"}),"sx","tx")]
 fixture_slots=witnessed_argument_slots(fixture_s,fixture_t,fixture_edges,fixture_p,fixture_c)
 assert [r["license"] for r in fixture_slots]==["productive_immediate_hypernym_role","exact_bilingual_role"]
 assert not witnessed_argument_slots({frozenset({"a"}):[]},fixture_t,fixture_edges[:1],fixture_p,fixture_c)
 role_rows={(r[0],r[1]):r for r in kept}
 role_records={(ev["source_language"],ev["source_id"]):ev for ev in evidence if "source_lemma" in ev and "target_lemma" in ev}
 role_edges={l:collections.defaultdict(list) for l in ("es","pt-BR")}
 role_noun_identities=collections.defaultdict(set)
 # Exact lexical dependency edges can reuse an already admitted
 # directional sense-cover noun. Equal cross-language inventories
 # are unnecessary here: the source noun is fully licensed, and the
 # translated lemma must independently fill the exact same role.
 role_direct_edges=collections.defaultdict(list)
 role_safe={"artifact","food","plant","object","location","act","attribute","cognition","communication","event","feeling","motive","phenomenon","process","quantity","relation","shape","state","substance","time","person"}
 for sl,src,tl,tgt,sp,tp,_ in kept:
  if sp!=tp or sp!="noun" or any(k in i for i in (src,tgt) for k in ("_wnctx_","_wnobjctx_","_wnanimal_")):continue
  ev=role_records.get((sl,src))
  if not ev:continue
  lex,other=ev["source_lemma"].casefold(),ev["target_lemma"].casefold()
  ss=frozenset(wn_data[sl].get((lex,"n"),set()));ts=frozenset(wn_data[tl].get((other,"n"),set()))
  if not ss or not ss<=ts or not {noun_classes.get(x) for x in ss}<=role_safe:continue
  # The actual runtime identity must represent the full source
  # inventory, not a curated narrower meaning or a scoped reading.
  if set(ev.get("shared_synsets",[]))!=ss:continue
  classes={noun_classes.get(x) for x in ss}
  if "person" in classes and (sl,src) not in specs and not any(r[:2]==(sl,src) for r in human_role_rows):continue
  # Require all source and destination senses to have the same
  # semantic class before reusing a directional edge for a role.
  # The target may have additional senses within that class only.
  if len(classes)==1 and {noun_classes.get(x) for x in ts}==classes:
   role_direct_edges[sl,lex].append((ss,src,tgt,other))
  if ss==ts:role_noun_identities[sl,lex].add((ss,src,tgt))
 for (l,lex),edges in sorted(role_noun_identities.items()):
  if len(edges)!=1:continue
  ss,src,tgt=next(iter(edges));role_edges[l][ss].append((src,tgt))
 def role_witnesses(lang,verb,kind,pos):
  out=collections.defaultdict(list)
  nouns=ud_objects[lang][verb] if kind=="obj" else ud_subjects[lang][verb,pos]
  for lex in sorted(nouns):
   ss=frozenset(wn_data[lang].get((lex,"n"),set()))
   if not ss or not {noun_classes.get(x) for x in ss}<=role_safe:continue
   sources=ud_object_sources[lang,verb,lex] if kind=="obj" else ud_subject_sources[lang,verb,pos,lex]
   if sources:out[ss].append({"lemma":lex,"sources":sorted(sources)})
  return out
 # A generic human subject is a typed semantic argument, not a
 # particular nominal lexeme. For predicates whose complete admitted
 # sense inventory explicitly licenses that role, use independently
 # witnessed human subjects in both languages. Qualified human nouns
 # already have controlled lexical/gender transfer; no unrestricted
 # noun or inferred person is introduced.
 human_subject_inventory={l:[] for l in ("es","pt-BR")}
 for sl,src,tl,tgt,sp,tp,_ in kept:
  if sp!=tp or sp!="noun" or "_wnctx_" in src or "_wnobjctx_" in src:continue
  ev=role_records.get((sl,src))
  if not ev:continue
  ss=set(ev.get("shared_synsets",[]))
  if not ss or {noun_classes.get(s) for s in ss}!={"person"}:continue
  if not ((sl,src) in specs and (tl,tgt) in specs) and not any(row[:2]==(sl,src) for row in human_role_rows):continue
  human_subject_inventory[sl].append({"source_id":src,"target_id":tgt,"shared_synsets":sorted(ss)})
 def human_role_witnesses(lang,verb,pos):
  evidence=[]
  for lex in sorted(ud_subjects[lang][verb,pos]):
   ss=wn_data[lang].get((lex,"n"),set())
   if ss and {noun_classes.get(x) for x in ss}=={"person"}:
    keys=ud_subject_sources[lang,verb,pos,lex]
    if keys:evidence.append({"kind":"human_nominal","lemma":lex,"synsets":sorted(ss),"sources":sorted(keys)})
  for pron in sorted(ud_speakers[lang][verb,pos]):
   keys=ud_speaker_sources[lang,verb,pos,pron]
   if keys:evidence.append({"kind":"explicit_speaker","pronoun":pron,"sources":sorted(keys)})
  return evidence
 def generic_human_slots(sl,tl,verb,target,pos):
  left=human_role_witnesses(sl,verb,pos);right=human_role_witnesses(tl,target,pos)
  if not left or not right:return []
  return [{**q,"license":"complete_generic_human_subject_with_bilingual_role_witnesses",
      "source_witnesses":left,"target_witnesses":right} for q in human_subject_inventory[sl]]
 def graph_slots(sl,tl,verb,target,kind,pos):
  source=role_witnesses(sl,verb,kind,pos);destination=role_witnesses(tl,target,kind,pos)
  edges=[(ss,ns,nt) for ss in sorted(source.keys()|destination.keys(),key=lambda x:tuple(sorted(x))) for ns,nt in sorted(set(role_edges[sl].get(ss,[])))]
  slots=witnessed_argument_slots(source,destination,edges,role_parents,role_children)
  seen={(q["source_id"],q["target_id"]) for q in slots}
  # A directly witnessed monosemous argument in one language can
  # align with a specific immediate semantic family in the other.
  # Require two distinct independently attested siblings in the
  # opposite corpus and an exact noun sense identity in transfer.
  # Unlike a coarse WordNet lexicographer class, this retains the
  # narrow semantic selection domain and positive argument evidence.
  if kind=="obj":
   def family_support(witnesses,syn):
    evidence=[]
    for parent in sorted(role_parents.get(syn,set())):
     if not 2<=len(role_children.get(parent,set()))<=32:continue
     siblings=[]
     for ss,observations in sorted(witnesses.items(),key=lambda kv:tuple(sorted(kv[0]))):
      if len(ss)==1 and observations and next(iter(ss)) in role_children[parent]:
       siblings.append({"synset":next(iter(ss)),"witnesses":observations})
     if len(siblings)>=2:evidence.append({"hypernym":parent,"witnesses":siblings})
    return evidence
   for ss,ns,nt in edges:
    if len(ss)!=1 or (ns,nt) in seen:continue
    syn=next(iter(ss))
    left=source.get(ss,[]);right=destination.get(ss,[])
    opposite=family_support(destination,syn) if left else family_support(source,syn) if right else []
    if not opposite:continue
    slots.append({"source_id":ns,"target_id":nt,"shared_synsets":[syn],
      "license":"literal_argument_with_independently_witnessed_narrow_target_family",
      "source_witnesses":left,"target_witnesses":right,"opposite_family":opposite})
    seen.add((ns,nt))
  source_lemmas=ud_objects[sl][verb] if kind=="obj" else ud_subjects[sl][verb,pos]
  target_lemmas=ud_objects[tl][target] if kind=="obj" else ud_subjects[tl][target,pos]
  for lex in sorted(source_lemmas):
   candidates=role_direct_edges.get((sl,lex),[])
   if len(candidates)!=1:continue
   senses,ns,nt,other=candidates[0]
   if other not in target_lemmas or (ns,nt) in seen:continue
   ss=ud_object_sources[sl,verb,lex] if kind=="obj" else ud_subject_sources[sl,verb,pos,lex]
   ts=ud_object_sources[tl,target,other] if kind=="obj" else ud_subject_sources[tl,target,pos,other]
   if not ss or not ts:continue
   slots.append({"source_id":ns,"target_id":nt,"shared_synsets":sorted(senses),
    "source_witnesses":[{"lemma":lex,"sources":sorted(ss)}],"target_witnesses":[{"lemma":other,"sources":sorted(ts)}],
    "license":"exact_bilingual_directional_lexical_role"})
   seen.add((ns,nt))
  return slots
 def admissible_roles(sl,tl,lex,other,sp):
  ss=wn_data[sl].get((lex,"v"),set());ts=wn_data[tl].get((other,"v"),set())
  # The source meaning inventory must be preserved. Source and target
  # sense differences may be asymmetric only with an independently
  # extracted complete directional dictionary record.
  direct=direct_index.get((sl,lex,"v"))
  complete=direct and direct.get("target_lemma")==other and direct.get("source_senses") and (sl,lex,"v") in cross_dictionary_edges
  generic=possible_iv if sp=="vi" else possible_vt
  if not ss or not ss<=ts or not ss<=generic or not ts<=generic:return False
  return ss==ts or bool(complete)
 role_graph=[];role_graph_counts=collections.Counter();role_subject_rows=set();role_speaker_rows=set();role_speaker_evidence=[]
 # Expand grammatical slots of already certified unscoped automatic
 # predicates without replacing their source/target lexical identities.
 changed_rows=[]
 for row in kept:
  sl,src,tl,tgt,sp,tp,objects=row
  ev=role_records.get((sl,src))
  if sp==tp and sp in {"vi","vt"} and src[3:].startswith(("framev_","framet_")) and "udctx_" not in src and ev:
   lex,other=ev["source_lemma"],ev["target_lemma"]
   if admissible_roles(sl,tl,lex,other,sp):
    subject_options=graph_slots(sl,tl,lex,other,"subj",sp)+generic_human_slots(sl,tl,lex,other,sp)
    for q in subject_options:
     # These existing automatic predicates were licensed through
     # generic human-subject frames. A nonhuman nominal subject
     # requires separately supported lexical predicate semantics.
     if {noun_classes.get(s) for s in q["shared_synsets"]}!={"person"}:continue
     entry=(sl,src,q["source_id"],tgt,q["target_id"])
     if entry in role_subject_rows:continue
     role_subject_rows.add(entry);role_graph.append({"row":list(entry),"role":"subj","source_verb":lex,"target_verb":other,**q})
    if sp=="vt":
     prior=set(objects.split(",")) if objects!="-" else set()
     slots=[q for q in graph_slots(sl,tl,lex,other,"obj",sp) if q["source_id"][3:] not in prior and
       all(noun_classes.get(s)!="person" for s in q["shared_synsets"])]
     if slots:
      row=(sl,src,tl,tgt,sp,tp,",".join(sorted(prior|{q["source_id"][3:] for q in slots})))
      for q in slots:role_graph.append({"row":[sl,src,q["source_id"],tgt,q["target_id"]],"role":"obj","source_verb":lex,"target_verb":other,**q})
      role_graph_counts[sl+"/existing_object_slots"]+=len(slots)
  changed_rows.append(row)
 kept=changed_rows
 # Recover missing directional predicate identities. Do not require
 # entire present-tense paradigms before a witnessed finite cell is
 # usable. Only explicit shared cells are admitted, with no generation
 # of unobserved endings. The complete direct bilingual source sense
 # record and independent role graph jointly license transfer.
 role_forms={l:collections.defaultdict(dict) for l in ("es","pt-BR")}
 for l in role_forms:
  for (lex,p,n,t),values in verb_forms[l].items():
   if len(values)==1 and t in {"present","past","imperfect","future","conditional"}:
    role_forms[l][lex][p,n,t]=values
 role_cell_sources={}
 for (l,lex,p,n,t),(surface,keys) in sorted(ud_finite_support.items()):
  if t not in {"present","past","imperfect","future","conditional"} or (lex,p,n,t) in verb_forms[l]:continue
  role_forms[l][lex][p,n,t]={surface}
  role_cell_sources[l,lex,p,n,t]=list(keys)
 occupied_roles=collections.defaultdict(set)
 for (l,ident),(lex,pos) in specs.items():
  if pos.startswith("v"):occupied_roles[l].add(lex.casefold())
 for sl,src,tl,tgt,sp,tp,_ in kept:
  ev=role_records.get((sl,src))
  if ev and sp.startswith("v"):
   occupied_roles[sl].add(ev["source_lemma"].casefold());occupied_roles[tl].add(ev["target_lemma"].casefold())
 # Include unique typed Apertium edges alongside complete DBnary
 # entries. These are alternatives for obtaining independent lexical
 # evidence, not permission to bypass full compatible-sense coverage.
 role_funnel=collections.Counter()
 role_dictionaries={}
 for (sl,lex,short),direct in sorted(direct_index.items()):
  if short=="v" and direct.get("source_senses") and (sl,lex,short) in cross_dictionary_edges:
   role_dictionaries[sl,lex]=(direct["target_lemma"],direct,cross_dictionary_edges[sl,lex,short])
 for (sl,lex,short),targets in sorted(role_apertium.items()):
  other=next(iter(targets))
  if (sl,lex) in role_dictionaries:
   if role_dictionaries[sl,lex][0]!=other:
    del role_dictionaries[sl,lex];role_funnel[sl+"/dictionary_conflict"]+=1
   continue
  direct=direct_index.get((sl,lex,short))
  if direct and direct["target_lemma"]!=other:
   role_funnel[sl+"/dictionary_conflict"]+=1;continue
  witness={"apertium_main_section_entries":sorted(targets[other]),"source_revision":"0a678afe063cc7243d2fab0495867d719d497efb","locale":"pt-BR"}
  role_dictionaries[sl,lex]=(other,{"source":"Apertium","target_lemma":other},[witness])
 # Apply the already established pure WordNet frame contract at
 # feature-cell granularity. The earlier complete-paradigm gate
 # required every present-tense person even for a usable first-person
 # cell. A unique typed dictionary edge and complete source-sense
 # cover license the same frame as the previous automatic compiler,
 # with the same human-subject and physical-object restrictions.
 # This is not the contextual role-graph gate: no nominal subject,
 # extra argument or missing finite cell is inferred from a corpus.
 partial_valency_records=[];partial_valency_counts=collections.Counter()
 verb_ids=collections.defaultdict(set);verb_cells=collections.defaultdict(lambda:collections.defaultdict(set))
 verb_surface_ids=collections.defaultdict(set);active_verbs={(r[0],r[1]) for r in kept if r[4] in {"vi","vt","vp","vc","vcl"}}
 for row in kept:
  sl,src,tl,tgt,sp,tp,_=row;ev=role_records.get((sl,src))
  if not ev or sp not in {"vi","vt","vp","vc","vcl"}:continue
  verb_ids[sl,ev["source_lemma"],sp].add(src);verb_ids[tl,ev["target_lemma"],tp].add(tgt)
 for l,i,pos,p,n,g,t,surface in formset:
  if pos in {"vi","vt","vp","vc","vcl"} and t in {"present","past","imperfect","future","conditional"}:
   verb_cells[l,i,pos][p,n,t].add(surface)
   verb_surface_ids[l,pos,p,n,surface].add(i)
 partial_plans=[]
 for (sl,lex),(other,direct,witnesses) in sorted(role_dictionaries.items()):
  tl="pt-BR" if sl=="es" else "es"
  ss=frozenset(wn_data[sl].get((lex,"v"),set()));ts=frozenset(wn_data[tl].get((other,"v"),set()))
  signature=frame_signature(ss);target_signature=frame_signature(ts)
  if not ss or not ss<=ts or not signature or signature!=target_signature:continue
  pos,lexfile,classes=signature
  if any((l,word) in {(lang,lemma.casefold()) for (lang,_),(lemma,p) in specs.items() if p.startswith("v")} for l,word in ((sl,lex),(tl,other))):continue
  src=cv_id(sl,lex,ss,pos);tgt=cv_id(tl,other,ts,pos)
  if (sl,src) in active_verbs or any((sl,i) in active_verbs for i in verb_ids[sl,lex,pos]):continue
  if verb_ids[sl,lex,pos]-{src} or verb_ids[tl,other,pos]-{tgt}:continue
  source=role_forms[sl].get(lex,{});target=role_forms[tl].get(other,{})
  cells=[]
  for p,n,t in sorted(source.keys()&target.keys()):
   if p not in {"1","3"}:continue
   sv,tv=source[p,n,t],target[p,n,t]
   if len(sv)!=1 or len(tv)!=1:continue
   if any(verb_cells[l,i,pos].get((p,n,t),set()) not in (set(),values) for l,i,values in ((sl,src,sv),(tl,tgt,tv))):continue
   if any(verb_surface_ids[l,pos,p,n,next(iter(values))]-{i} for l,i,values in ((sl,src,sv),(tl,tgt,tv))):continue
   cells.append((p,n,t,next(iter(sv)),next(iter(tv))))
  if not cells:
   partial_valency_counts[sl+"/no_nonconflicting_shared_cell"]+=1;continue
  partial_plans.append((sl,src,tl,tgt,lex,other,pos,ss,ts,lexfile,classes,cells,direct,witnesses))
 # Proposals are resolved globally, not by lexical traversal order.
 # Repeated use of the same target ID is legitimate; conflicting
 # identities for an identical finite reading are withheld.
 partial_claims=collections.defaultdict(set)
 for sl,src,tl,tgt,lex,other,pos,ss,ts,lexfile,classes,cells,direct,witnesses in partial_plans:
  for p,n,t,sv,tv in cells:
   partial_claims[sl,pos,p,n,sv].add(src);partial_claims[tl,pos,p,n,tv].add(tgt)
 for sl,src,tl,tgt,lex,other,pos,ss,ts,lexfile,classes,cells,direct,witnesses in partial_plans:
  usable=[(p,n,t,sv,tv) for p,n,t,sv,tv in cells
    if partial_claims[sl,pos,p,n,sv]=={src} and partial_claims[tl,pos,p,n,tv]=={tgt}]
  if not usable:continue
  if (sl,src) in active_verbs:continue
  for p,n,t,sv,tv in usable:
   for l,i,word,surface in ((sl,src,lex,sv),(tl,tgt,other,tv)):
    if (l,word,p,n,t) in role_cell_sources:origin="UD_independent_partial_valency_cell"
    elif l=="pt-BR":origin="PortiLexicon_attested_partial_valency_cell"
    elif (word,p,n,t) in historical_cells:origin="UniMorph_historical_partial_valency_cell"
    else:origin="UniMorph_attested_partial_valency_cell"
    add(l,i,pos,p,n,"-",t,surface,origin)
    verb_cells[l,i,pos][p,n,t].add(surface);verb_surface_ids[l,pos,p,n,surface].add(i)
  row=(sl,src,tl,tgt,pos,pos,"__class_only__" if pos=="vt" else "-")
  kept.append(row);active_verbs.add((sl,src))
  occupied_roles[sl].add(lex);occupied_roles[tl].add(other)
  if pos=="vt":auto_class_policy.append((sl,src,",".join(sorted(classes))))
  ev={"source_language":sl,"source_id":src,"target_id":tgt,"source_lemma":lex,"target_lemma":other,
      "shared_synsets":sorted(ss),"target_documented_synsets":sorted(ts),"verb_lexfile":lexfile,
      "generic_english_frames":[1,2] if pos=="vi" else [8],"argument_classes":list(classes),
      "direct_corroboration":direct,"dictionary_witnesses":witnesses,"attested_shared_finite_cells":[list(x) for x in usable],
      "scope":"existing complete-sense pure valency contract; explicit subject, attested finite cells only; UNREVIEWED"}
  evidence.append(ev);partial_valency_records.append(ev);predicate_evidence[sl,src]=ev
  partial_valency_counts[sl+"/"+pos]+=1
 morph_stats["partial_pure_valency_inventory"]=dict(partial_valency_counts)
 role_candidates={}
 for (sl,lex),(other,direct,witnesses) in sorted(role_dictionaries.items()):
  tl="pt-BR" if sl=="es" else "es"
  role_funnel[sl+"/lexical_edges"]+=1
  if lex in occupied_roles[sl] or other in occupied_roles[tl]:
   role_funnel[sl+"/occupied_identity"]+=1;continue
  forms=role_forms[sl].get(lex,{});target_forms=role_forms[tl].get(other,{})
  common=sorted(forms.keys()&target_forms.keys())
  if not any(k[0] in {"1","3"} for k in common):
   role_funnel[sl+"/no_shared_finite_cell"]+=1;continue
  for pos in ("vi","vt"):
   ss=set(wn_data[sl].get((lex,"v"),set()));ts=set(wn_data[tl].get((other,"v"),set()))
   sp=simple_role_partition(ss,simple_role_frames,pos);tp=simple_role_partition(ts,simple_role_frames,pos)
   sig=frame_signature(ss);target_sig=frame_signature(ts)
   # Complete simple-valency signatures are an independent lexical
   # semantic contract. A unique typed dictionary edge may select a
   # full directional sense cover, including a target with additional
   # senses of the identical grammatical and semantic signature.
   pure=bool(ss and ss<=ts and sig and sig==target_sig and sig[0]==pos)
   if pure:
    compatible={s:({2} if pos=="vi" else {8}) for s in ss};partitioned=False
   elif admissible_roles(sl,tl,lex,other,pos):
    compatible={s:({2} if pos=="vi" else {8}) for s in ss}
    partitioned=False
   elif sp and tp and all(tp.get(k)==v for k,v in sp.items()) and (
      sp==tp or (direct.get("source_senses") and (sl,lex,"v") in cross_dictionary_edges)):
    compatible=sp;partitioned=True
   else:
    role_funnel[sl+"/"+pos+"/unresolved_sense_partition"]+=1;continue
   role_funnel[sl+"/"+pos+"/sense_compatible"]+=1
   # Explicit subject types must be compatible with every surviving
   # sense, including senses not distinguished by the role witnesses.
   common_frames=set.intersection(*(set(v) for v in compatible.values()))
   def subject_ok(q):
    classes={noun_classes.get(s) for s in q["shared_synsets"]}
    if classes=={"person"}:return (2 if pos=="vi" else 8) in common_frames
    return bool(classes and "person" not in classes and (1 if pos=="vi" else 11) in common_frames)
   subjects=[q for q in graph_slots(sl,tl,lex,other,"subj",pos) if subject_ok(q)]
   # Separate, explicitly witnessed speaker role. Every surviving
   # predicate sense must admit a human subject and both languages
   # must have the same overt speaker pronoun/valency observation.
   speakers=[]
   if (2 if pos=="vi" else 8) in common_frames:
    left=human_role_witnesses(sl,lex,pos);right=human_role_witnesses(tl,other,pos)
    if left and right:
     # Human role evidence and finite person/number are independent
     # dimensions. Overt I/we preserve speaker reference; shared
     # morphological cells, not corpus frequency, license agreement.
     existing={(q["source_id"],q["target_id"]) for q in subjects}
     subjects.extend(q for q in generic_human_slots(sl,tl,lex,other,pos) if (q["source_id"],q["target_id"]) not in existing)
     for pron in ("i","we"):
      if not any(k[:2]==("1","sg" if pron=="i" else "pl") for k in common):continue
      speakers.append({"pronoun":pron,"source_role_witnesses":left,"target_role_witnesses":right,
       "source_corpora":sorted({s for w in left for s in w["sources"]}),
       "target_corpora":sorted({s for w in right for s in w["sources"]})})
   # Pure generic WordNet signatures explicitly distinguish human
   # subjects, and complete ordinary uses of the same directional
   # valency must independently occur in each language. Subject
   # lexical identity is not a grammatical frame. Do not require the
   # same overt pronoun or noun to recur in two unrelated corpora.
   class_witnesses={}
   pure_witness={}
   if pure:
    if pos=="vi":
     left=sorted(ud_iv_sources[sl,lex]);right=sorted(ud_iv_sources[tl,other])
     if left and right:pure_witness={"source_corpora":left,"target_corpora":right,"role":"complete_intransitive"}
    else:
     def physical_objects(lang,verb):
      out=collections.defaultdict(dict)
      for noun in sorted(ud_objects[lang][verb]):
       senses=wn_data[lang].get((noun,"n"),set());classes={noun_classes.get(s) for s in senses}
       if not senses or len(classes)!=1:continue
       cls=next(iter(classes))
       if cls not in sig[2]:continue
       sources=ud_object_sources[lang,verb,noun]
       if sources:out[cls][noun]={"synsets":sorted(senses),"sources":sorted(sources)}
      return out
     left=physical_objects(sl,lex);right=physical_objects(tl,other)
     for cls in sorted(left.keys()&right.keys()):
      # Require distinct observed argument meanings, not spelling
      # variants of one noun, on both sides of the same predicate.
      if len({tuple(x["synsets"]) for x in left[cls].values()})<2 or len({tuple(x["synsets"]) for x in right[cls].values()})<2:continue
      class_witnesses[cls]={"source":left[cls],"target":right[cls]}
     if class_witnesses:
      pure_witness={"source_corpora":sorted({k for w in class_witnesses.values() for n in w["source"].values() for k in n["sources"]}),
       "target_corpora":sorted({k for w in class_witnesses.values() for n in w["target"].values() for k in n["sources"]}),
       "role":"complete_generic_transitive_physical_object","classes":class_witnesses}
    if pure_witness:
     prior={(q["source_id"],q["target_id"]) for q in subjects}
     for q in human_subject_inventory[sl]:
      if (q["source_id"],q["target_id"]) in prior:continue
      subjects.append({**q,"license":"complete_generic_human_valency_with_independent_bilingual_corpus_evidence",
       "source_witnesses":pure_witness["source_corpora"],"target_witnesses":pure_witness["target_corpora"]})
     for pron in ("i","we"):
      if any(q["pronoun"]==pron for q in speakers) or not any(k[:2]==("1","sg" if pron=="i" else "pl") for k in common):continue
      speakers.append({"pronoun":pron,"source_corpora":pure_witness["source_corpora"],
       "target_corpora":pure_witness["target_corpora"],"valency_evidence":pure_witness})
   if not subjects and not speakers:
    role_funnel[sl+"/"+pos+"/no_subject_witness"]+=1;continue
   objects=[q for q in graph_slots(sl,tl,lex,other,"obj",pos) if all(noun_classes.get(s)!="person" for s in q["shared_synsets"])] if pos=="vt" else []
   if pos=="vt" and not objects and not class_witnesses:
    role_funnel[sl+"/"+pos+"/no_object_witness"]+=1;continue
   role_candidates[sl,lex,pos]=(tl,other,common,subjects,objects,direct,witnesses,compatible,partitioned,speakers,class_witnesses,pure_witness)
   role_funnel[sl+"/"+pos+"/candidate"]+=1
 # If the same target lemma would acquire competing identities in
 # either direction, withhold both. Reuse an identity for the exact
 # same bilingual pair, but never infer a reverse mapping.
 incoming_roles=collections.defaultdict(set)
 for (sl,lex,pos),(tl,other,*_) in role_candidates.items():incoming_roles[tl,other,pos].add(lex)
 for (sl,lex,pos),(tl,other,common,subjects,objects,direct,witnesses,compatible,partitioned,speakers,class_witnesses,pure_witness) in sorted(role_candidates.items()):
  if len(incoming_roles[tl,other,pos])!=1 or ((tl,other,pos) in role_candidates and role_candidates[tl,other,pos][1]!=lex):
   role_graph_counts[sl+"/competing_predicate_identity"]+=1;continue
  pair=(lex,other) if sl=="es" else (other,lex)
  def graph_id(l):
   return ("es_" if l=="es" else "pt_")+("framev_" if pos=="vi" else "framet_")+"rolegraph_"+digest("|".join(pair).encode())[:20]
  src,tgt=graph_id(sl),graph_id(tl)
  # Preserve all independently attested finite readings, including
  # homographs. The parser, not a first-match heuristic, disambiguates.
  for lang,lemma,ident in ((sl,lex,src),(tl,other,tgt)):
   for (p,n,tense),values in sorted(role_forms[lang][lemma].items()):
    for surface in sorted(values):
     origin="PortiLexicon-UD_role_graph" if lang=="pt-BR" else "UniMorph_historical_role_graph" if (lemma,p,n,tense) in historical_cells else "UniMorph_role_graph"
     if (lang,lemma,p,n,tense) in role_cell_sources:origin="independently_corroborated_role_graph_cell"
     add(lang,ident,pos,p,n,"-",tense,surface,origin)
  # No infinitive or auxiliary form is inferred for a restricted
  # finite dependency graph. Such constructions remain unsupported.
  row=(sl,src,tl,tgt,pos,pos,",".join(sorted({q["source_id"][3:] for q in objects})) if objects else "__class_only__" if class_witnesses else "-")
  kept.append(row)
  if class_witnesses:
   auto_class_policy.append((sl,src,",".join(sorted(class_witnesses))))
   role_graph_counts[sl+"/productive_physical_object_classes"]+=len(class_witnesses)
  ev={"source_language":sl,"source_id":src,"target_id":tgt,"source_lemma":lex,"target_lemma":other,
      "shared_synsets":sorted(compatible),"source_documented_synsets":sorted(wn_data[sl][lex,"v"]),"target_documented_synsets":sorted(wn_data[tl][other,"v"]),
      "explicit_role_partition":partitioned,"compatible_generic_frames":{k:sorted(v) for k,v in sorted(compatible.items())},
      "pure_generic_valency_evidence":pure_witness,"physical_object_class_witnesses":class_witnesses,
      "direct_corroboration":direct,"independent_dictionary_witnesses":witnesses,
      "shared_finite_cells":common,"supplemented_finite_cells":[{"language":l,"lemma":lexeme,"cell":[p,n,t],"sources":keys} for (l,lexeme,p,n,t),keys in sorted(role_cell_sources.items()) if (l,lexeme) in {(sl,lex),(tl,other)}],"scope":"finite, explicit nominal subject and independently witnessed argument roles; UNREVIEWED"}
  evidence.append(ev);predicate_evidence[sl,src]=ev
  for role,slots in (("subj",subjects),("obj",objects)):
   for q in slots:
    entry=(sl,src,q["source_id"],tgt,q["target_id"])
    if role=="subj":role_subject_rows.add(entry)
    role_graph.append({"row":list(entry),"role":role,"source_verb":lex,"target_verb":other,**q})
  for speaker in speakers:
   entry=(sl,src,speaker["pronoun"],tgt)
   role_speaker_rows.add(entry)
   role_speaker_evidence.append({"row":list(entry),"source_verb":lex,"target_verb":other,**speaker,"quality":"UNREVIEWED"})
  role_graph_counts[sl+"/new_predicates"]+=1
  role_graph_counts[sl+"/speaker_roles"]+=len(speakers)
 role_graph_counts.update(collections.Counter(r["row"][0]+"/"+r["role"]+"/"+r["license"] for r in role_graph))
 morph_stats["directional_dependency_role_graph"]={"admitted":dict(role_graph_counts),"candidate_predicate_frames":len(role_candidates),"selection_funnel":dict(role_funnel)}
 # Explicit joint frames use actual bilingual dependency structure, not
 # a WordNet English generic frame as a proxy for Spanish/Portuguese.
 # Lexical equivalence is still a COMPLETE source documented sense
 # cover plus an independently witnessed directional dictionary edge.
 joint_observed=collections.defaultdict(set)
 for l,key in (("es","ud-es-train"),("es","ud-es-ancora-train"),("pt-BR","ud-pt-train"),("pt-BR","ud-pt-porttinari-train")):
  with (a.cache/key).open(encoding="utf-8") as source:
   for verb,kind,subject,obj in ud_joint_core_frames(source,l):
    joint_observed[l,verb,kind,subject,obj].add(key)
 joint_by_verb=collections.defaultdict(list)
 for (l,verb,kind,subject,obj),sources in sorted(joint_observed.items()):
  joint_by_verb[l,verb].append((kind,subject,obj,sources))
 joint_nouns=collections.defaultdict(set)
 joint_existing={(l,v) for l in occupied_roles for v in occupied_roles[l]}
 current_evidence={(e["source_language"],e["source_id"]):e for e in evidence}
 for sl,src,tl,tgt,sp,tp,_ in kept:
  ev=current_evidence.get((sl,src))
  if not ev:continue
  if sp.startswith("v"):
   if "source_lemma" in ev:joint_existing.add((sl,ev["source_lemma"]));joint_existing.add((tl,ev["target_lemma"]))
  if sp!=tp or sp!="noun" or any(x in src or x in tgt for x in ("_wnctx_","_wnobjctx_")) or "source_lemma" not in ev:continue
  lex,other=ev["source_lemma"],ev["target_lemma"]
  ss=wn_data[sl].get((lex,"n"),set());ts=wn_data[tl].get((other,"n"),set())
  curated=(sl,src) in specs and (tl,tgt) in specs
  if not curated and (not ss or not ss<=ts or set(ev.get("shared_synsets",[]))!=ss):continue
  if not curated and any(noun_classes.get(x) in {None,"person","animal"} for x in ss|ts):continue
  joint_nouns[sl,lex].add((src,tgt,other))
 def joint_noun(l,lex):
  v=joint_nouns[l,lex]
  return next(iter(v)) if len(v)==1 else None
 joint_counts=collections.Counter();joint_plans=[]
 pron_cells={"i":("1","sg"),"we":("1","pl"),"he":("3","sg"),"she":("3","sg"),"they_m":("3","pl"),"they_f":("3","pl")}
 for (sl,lex),(other,direct,witnesses) in sorted(role_dictionaries.items()):
  tl="pt-BR" if sl=="es" else "es"
  if (sl,lex) in joint_existing or (tl,other) in joint_existing:continue
  ss=set(wn_data[sl].get((lex,"v"),set()));ts=set(wn_data[tl].get((other,"v"),set()))
  if not ss or not ss<=ts:
   joint_counts[sl+"/missing_complete_lexical_cover"]+=1;continue
  common=role_forms[sl].get(lex,{}).keys()&role_forms[tl].get(other,{}).keys()
  if not common:continue
  slots=collections.defaultdict(list)
  for kind,subject,obj,sources in joint_by_verb[sl,lex]:
   pos="vi" if obj=="-" else "vt"
   if kind=="pron":
    ns=nt=target_subject=subject
    required={pron_cells[subject]}
   else:
    edge=joint_noun(sl,subject)
    if not edge:continue
    ns,nt,target_subject=edge;required={("3","sg"),("3","pl")}
   if obj=="-":os=ot=target_object="-"
   else:
    edge=joint_noun(sl,obj)
    if not edge:continue
    os,ot,target_object=edge
    # No automatic transfer of personal-a or human specificity.
    senses=wn_data[sl].get((obj,"n"),set())
    if not senses or any(noun_classes.get(x) in {None,"person","animal"} for x in senses):continue
   target_sources=joint_observed.get((tl,other,kind,target_subject,target_object))
   if not target_sources:continue
   cells=sorted(k for k in common if k[:2] in required)
   if not cells:continue
   slots[pos].append({"subject_kind":kind,"source_subject":ns,"target_subject":nt,
    "source_object":os,"target_object":ot,"source_lemmas":[lex,subject,obj],
    "target_lemmas":[other,target_subject,target_object],
    "source_corpora":sorted(sources),"target_corpora":sorted(target_sources),"finite_cells":cells})
  for pos,records in sorted(slots.items()):
   pair=(lex,other) if sl=="es" else (other,lex)
   identity=("framev_" if pos=="vi" else "framet_")+"joint_"+digest("|".join(pair).encode())[:20]
   src=("es_" if sl=="es" else "pt_")+identity;tgt=("pt_" if sl=="es" else "es_")+identity
   joint_plans.append((sl,src,tl,tgt,lex,other,pos,ss,ts,direct,witnesses,records))
 # Global conflict check against previous and newly proposed verb
 # identities, including person/number features. No first-hit ranking.
 joint_claims=collections.defaultdict(set)
 for l,i,p,person,n,g,t,surface in formset:
  if p in {"vi","vt","vc","vp","vcl"} and t in {"present","past","imperfect","future","conditional"}:
   joint_claims[l,p,person,n,surface].add(i)
 for sl,src,tl,tgt,lex,other,pos,ss,ts,direct,witnesses,records in joint_plans:
  for k in sorted({tuple(cell) for record in records for cell in record["finite_cells"]}):
   p,n,t=k
   for l,i,word in ((sl,src,lex),(tl,tgt,other)):
    for surface in role_forms[l][word][k]:joint_claims[l,pos,p,n,surface].add(i)
 joint_rows=set();joint_evidence=[]
 for sl,src,tl,tgt,lex,other,pos,ss,ts,direct,witnesses,records in joint_plans:
  usable={}
  for k in sorted({tuple(cell) for record in records for cell in record["finite_cells"]}):
   p,n,t=k
   sv=role_forms[sl][lex][k];tv=role_forms[tl][other][k]
   if len(sv)!=1 or len(tv)!=1:continue
   a1,b1=next(iter(sv)),next(iter(tv))
   if joint_claims[sl,pos,p,n,a1]!={src} or joint_claims[tl,pos,p,n,b1]!={tgt}:continue
   usable[k]=(a1,b1)
  accepted=[record for record in records if any(tuple(k) in usable for k in record["finite_cells"])]
  if not accepted:continue
  for (p,n,t),(sv,tv) in sorted(usable.items()):
   for l,i,word,surface in ((sl,src,lex,sv),(tl,tgt,other,tv)):
    origin="UD_independently_attested_joint_cell" if (l,word,p,n,t) in role_cell_sources else "PortiLexicon_attested_joint_cell" if l=="pt-BR" else "UniMorph_historical_joint_cell" if (word,p,n,t) in historical_cells else "UniMorph_attested_joint_cell"
    add(l,i,pos,p,n,"-",t,surface,origin)
  objects=sorted({record["source_object"][3:] for record in accepted if record["source_object"]!="-"})
  kept.append((sl,src,tl,tgt,pos,pos,",".join(objects) if objects else "-"))
  ev={"source_language":sl,"source_id":src,"target_id":tgt,"source_lemma":lex,"target_lemma":other,
    "shared_synsets":sorted(ss),"target_documented_synsets":sorted(ts),"direct_corroboration":direct,
    "dictionary_witnesses":witnesses,"scope":"complete lexical directional cover and independent JOINT core dependency role evidence; UNREVIEWED"}
  evidence.append(ev)
  for record in accepted:
   row=(sl,src,record["subject_kind"],record["source_subject"],record["source_object"],tgt,record["target_subject"],record["target_object"])
   if row in joint_rows:continue
   joint_rows.add(row)
   joint_evidence.append({"row":list(row),**record,"quality":"UNREVIEWED"})
   if record["subject_kind"]=="noun":
    role_subject_rows.add((sl,src,record["source_subject"],tgt,record["target_subject"]))
  joint_counts[sl+"/"+pos+"/admitted_predicates"]+=1

 # Generalize a COMPLETE directional lexical cover through typed joint
 # core arguments. The older graph required the identical subject and
 # object lemmas in two unrelated corpora. That intersection is empty.
 # Here actual joint dependency roles must agree in semantic type, and
 # each nonhuman nominal argument must be independently witnessed in
 # at least one language. Both languages still attest the full role
 # shape. All documented source senses map to the same target lemma;
 # a WordNet positive generic frame checks compatibility without
 # treating an absent English frame as a negative Iberian assertion.
 typed_counts=collections.Counter();typed_evidence=[]
 thing_iv=wordnet_generic_subject_frames(a.cache/"princeton-wn30",1)
 thing_vt=wordnet_generic_subject_frames(a.cache/"princeton-wn30",11)
 human_ids={"person","friend","friend_f","child","girl","boy","teacher","teacher_f","doctor","doctor_f","student","mother","father","sister","brother","baby","man","woman"}
 qualified_ids={(q[0],q[1]) for q in human_role_rows}
 typed_human_lemmas=collections.defaultdict(set);typed_humans=collections.defaultdict(set)
 active_rows={(row[0],row[1]):row for row in kept}
 ev_by_id={(e["source_language"],e["source_id"]):e for e in evidence}
 for sl,src,tl,tgt,sp,tp,_ in kept:
  if sp!=tp or sp!="noun":continue
  if (src[3:] in human_ids and tgt[3:] in human_ids) or (sl,src) in qualified_ids:
   typed_humans[sl].add((src,tgt))
   ev=ev_by_id.get((sl,src),{})
   if ev.get("source_lemma"):typed_human_lemmas[sl].add(ev["source_lemma"])
   if ev.get("target_lemma"):typed_human_lemmas[tl].add(ev["target_lemma"])
 def typed_noun_class(lang,lemma):
  if lemma in typed_human_lemmas[lang]:return "person"
  senses=supplemental_senses(lang,lemma,"n")
  classes={noun_classes.get(s) for s in senses}
  if len(classes)==1:
   value=next(iter(classes))
   if value is not None:return value
  return None
 typed_noun_edges=collections.defaultdict(set);typed_reverse_edges=collections.defaultdict(set)
 for sl,src,tl,tgt,sp,tp,_ in kept:
  if sp!=tp or sp!="noun" or any(k in src or k in tgt for k in ("_wnctx_","_wnobjctx_","_wnanimal_")):continue
  ev=ev_by_id.get((sl,src),{})
  lex,other=ev.get("source_lemma"),ev.get("target_lemma")
  if not lex or not other:continue
  cls=typed_noun_class(sl,lex)
  if not cls or cls in {"person","animal","body"} or cls!=typed_noun_class(tl,other):continue
  ss=supplemental_senses(sl,lex,"n");ts=supplemental_senses(tl,other,"n")
  curated=(sl,src) in specs and (tl,tgt) in specs
  if not curated and (not ss or not ss<=ts or set(ev.get("shared_synsets",[]))!=ss):continue
  edge=(src,tgt,lex,other,cls)
  typed_noun_edges[sl,lex].add(edge);typed_reverse_edges[sl,other].add(edge)
 def source_noun_edges(l,lex,cls):
  edges=typed_noun_edges[l,lex]
  return {e for e in edges if e[4]==cls} if len(edges)==1 else set()
 def target_noun_edges(l,lex,cls):
  # Different source synonyms may translate to the same target. Each
  # must have its own complete directional evidence and unique source ID.
  return {e for e in typed_reverse_edges[l,lex] if e[4]==cls and len(typed_noun_edges[l,e[2]])==1}
 typed_profiles=collections.defaultdict(lambda:collections.defaultdict(list))
 for (l,verb,kind,subject,obj),sources in sorted(joint_observed.items()):
  # An overt first-person speaker is an independently identified human.
  # Third-person pronouns alone do not prove an animate role.
  sc="person" if kind=="pron" and subject in {"i","we"} else typed_noun_class(l,subject) if kind=="noun" else None
  oc="none" if obj=="-" else typed_noun_class(l,obj)
  if not sc or not oc or sc in {"animal","body"} or oc in {"person","animal","body"}:continue
  typed_profiles[l,verb][sc,oc].append({"kind":kind,"subject":subject,"object":obj,"sources":sorted(sources)})
 typed_identity=collections.defaultdict(set);typed_identity_senses=collections.defaultdict(set)
 for sl,src,tl,tgt,sp,tp,_ in kept:
  if sp not in {"vi","vt","vc","vp","vcl"}:continue
  ev=ev_by_id.get((sl,src),{})
  if not ev.get("source_lemma"):continue
  typed_identity[sl,ev["source_lemma"],sp].add(src)
  typed_identity[tl,ev["target_lemma"],tp].add(tgt)
  typed_identity_senses[sl,src].update(ev.get("shared_synsets",[]))
  typed_identity_senses[tl,tgt].update(ev.get("shared_synsets",[]))
 for (l,i),(lemma,pos) in specs.items():
  if pos in {"vi","vt","vc","vp","vcl"}:typed_identity[l,lemma.casefold(),pos].add(i)
 typed_cells=collections.defaultdict(lambda:collections.defaultdict(set));typed_surface_claims=collections.defaultdict(set)
 for l,i,pos,p,n,g,t,surface in formset:
  if pos in {"vi","vt","vc","vp","vcl"} and t in {"present","past","imperfect","future","conditional"}:
   typed_cells[l,i,pos][p,n,t].add(surface);typed_surface_claims[l,pos,p,n,surface].add(i)
 def typed_id(l,lex,pos):
  return ("es_" if l=="es" else "pt_")+("framev_" if pos=="vi" else "framet_")+"joint_type_"+digest((l+"|"+lex+"|"+pos).encode())[:20]
 typed_plans=[]
 for (sl,lex),(other,direct,witnesses) in sorted(role_dictionaries.items()):
  tl="pt-BR" if sl=="es" else "es"
  # Never introduce a competing analysis for an already loaded lemma.
  if any(typed_identity[sl,lex,p] for p in ("vi","vt","vc","vp","vcl")):continue
  ss=supplemental_senses(sl,lex,"v");ts=supplemental_senses(tl,other,"v")
  if not ss or not ss<=ts:
   typed_counts[sl+"/no_complete_source_cover"]+=1;continue
  source_profiles=typed_profiles[sl,lex];target_profiles=typed_profiles[tl,other]
  common_profiles=source_profiles.keys()&target_profiles.keys()
  if not common_profiles:
   typed_counts[sl+"/no_common_joint_role_type"]+=1;continue
  slots=collections.defaultdict(list)
  for sc,oc in sorted(common_profiles):
   pos="vi" if oc=="none" else "vt"
   eligible=(possible_iv if sc=="person" else thing_iv) if pos=="vi" else (possible_vt if sc=="person" else thing_vt)
   compatible=ss&eligible
   if not compatible:
    typed_counts[sl+"/"+pos+"/no_positive_generic_frame"]+=1;continue
   left=source_profiles[sc,oc];right=target_profiles[sc,oc]
   role_pairs=set()
   # Exact nominal witnesses originate in either corpus, but must
   # transfer through a unique admitted lexical identity. Human
   # subjects can be substituted by the certified semantic type,
   # while nonhuman subject-object pairs are never cross-multiplied.
   if sc=="person":
    subjects={("noun",n,nt) for n,nt in typed_humans[sl]}
    subjects.update(("pron",p,p) for p in pron_cells)
    if oc=="none":objects={("-","-")}
    else:
     objects={(x[0],x[1]) for w in left for x in source_noun_edges(sl,w["object"],oc)}
     objects.update((x[0],x[1]) for w in right for x in target_noun_edges(sl,w["object"],oc))
    role_pairs.update((k,sub,tsub,obj,tobj) for k,sub,tsub in subjects for obj,tobj in objects)
   else:
    for records,from_source in ((left,True),(right,False)):
     for w in records:
      if w["kind"]!="noun":continue
      edges=source_noun_edges if from_source else target_noun_edges
      subs=edges(sl,w["subject"],sc)
      objects={("-","-")} if oc=="none" else {(x[0],x[1]) for x in edges(sl,w["object"],oc)}
      role_pairs.update(("noun",x[0],x[1],obj,tobj) for x in subs for obj,tobj in objects)
   for kind,sub,tsub,obj,tobj in sorted(role_pairs):
    required={pron_cells[sub]} if kind=="pron" else {("3","sg"),("3","pl")}
    slots[pos].append({"subject_kind":kind,"source_subject":sub,"target_subject":tsub,
     "source_object":obj,"target_object":tobj,"subject_type":sc,"object_type":oc,
     "source_type_witnesses":left[:16],"target_type_witnesses":right[:16],
     "compatible_generic_synsets":sorted(compatible),"required":required})
  for pos,records in sorted(slots.items()):
   if not records:continue
   src=typed_id(sl,lex,pos)
   targets=typed_identity[tl,other,pos]
   if len(targets)>1:continue
   tgt=next(iter(targets)) if targets else typed_id(tl,other,pos)
   if targets and not ss<=typed_identity_senses[tl,tgt]:continue
   source=role_forms[sl].get(lex,{})
   target=typed_cells[tl,tgt,pos] if targets else role_forms[tl].get(other,{})
   usable=[]
   for p,n,t in sorted(source.keys()&target.keys()):
    if not any((p,n) in rec["required"] for rec in records):continue
    sv,tv=source[p,n,t],target[p,n,t]
    if len(sv)!=1 or len(tv)!=1:continue
    a1,b1=next(iter(sv)),next(iter(tv))
    if typed_surface_claims[sl,pos,p,n,a1] or typed_surface_claims[tl,pos,p,n,b1]-{tgt}:continue
    usable.append((p,n,t,a1,b1))
   if not usable:
    typed_counts[sl+"/"+pos+"/no_shared_finite_cell"]+=1;continue
   typed_plans.append((sl,src,tl,tgt,lex,other,pos,ss,ts,direct,witnesses,records,usable,bool(targets)))
 proposals=collections.defaultdict(set)
 for sl,src,tl,tgt,lex,other,pos,ss,ts,direct,witnesses,records,usable,reuse in typed_plans:
  for p,n,t,sv,tv in usable:
   proposals[sl,pos,p,n,sv].add(src);proposals[tl,pos,p,n,tv].add(tgt)
 for sl,src,tl,tgt,lex,other,pos,ss,ts,direct,witnesses,records,usable,reuse in typed_plans:
  usable=[cell for cell in usable if proposals[sl,pos,cell[0],cell[1],cell[3]]=={src} and proposals[tl,pos,cell[0],cell[1],cell[4]]=={tgt}]
  records=[rec for rec in records if any(cell[:2] in rec["required"] for cell in usable)]
  if not records or (sl,src) in active_rows:continue
  for p,n,t,sv,tv in usable:
   for l,i,word,surface in ((sl,src,lex,sv),(tl,tgt,other,tv)):
    if l==tl and reuse:continue
    origin="UD_corroborated_typed_core_cell" if (l,word,p,n,t) in role_cell_sources else "PortiLexicon_typed_core_cell" if l=="pt-BR" else "UniMorph_historical_typed_core_cell" if (word,p,n,t) in historical_cells else "UniMorph_typed_core_cell"
    add(l,i,pos,p,n,"-",t,surface,origin)
  objects=sorted({rec["source_object"][3:] for rec in records if rec["source_object"]!="-"})
  row=(sl,src,tl,tgt,pos,pos,",".join(objects) if objects else "-")
  kept.append(row);active_rows[sl,src]=row
  ev={"source_language":sl,"source_id":src,"target_language":tl,"target_id":tgt,"source_lemma":lex,"target_lemma":other,
   "shared_synsets":sorted(ss),"target_documented_synsets":sorted(ts),"direct_corroboration":direct,"dictionary_witnesses":witnesses,
   "finite_cells":usable,"scope":"complete directional lexical cover; independently attested joint semantic role types and exact nominal witnesses; UNREVIEWED"}
  evidence.append(ev)
  for rec in records:
   frame=(sl,src,rec["subject_kind"],rec["source_subject"],rec["source_object"],tgt,rec["target_subject"],rec["target_object"])
   if frame in joint_rows:continue
   joint_rows.add(frame)
   entry={"row":list(frame),**{k:v for k,v in rec.items() if k!="required"},"quality":"UNREVIEWED","scope":"typed_joint_core"}
   typed_evidence.append(entry);joint_evidence.append(entry)
   if rec["subject_kind"]=="noun":role_subject_rows.add((sl,src,rec["source_subject"],tgt,rec["target_subject"]))
  typed_counts[sl+"/"+pos+"/admitted_predicates"]+=1
 typed_counts.update(collections.Counter(ev["row"][0]+"/joint_slots" for ev in typed_evidence))
 morph_stats["typed_joint_core_frames"]=dict(typed_counts)
 joint_counts.update(collections.Counter(row[0]+"/joint_slots" for row in joint_rows))
 morph_stats["joint_bilingual_core_frames"]=dict(joint_counts)
 # Extend existing authored literal transitive frames with independently
 # attested object identities. Do not introduce an unconstrained verb
 # sense or relax source agreement. Both languages must attest the
 # same lexical object and the directional noun must have a complete
 # compatible sense cover. Limit new slots to the semantic domains of
 # the authored object inventory, excluding animate objects.
 literal_frames={"buy","sell","eat","drink","read","write","open","close","carry","repair","build","lose","bring","keep","paint","prepare","wash","clean","cut"}
 curated_object_evidence=[]
 for idx,row in enumerate(kept):
  sl,src,tl,tgt,sp,tp,objects=row
  if sp!=tp or sp!="vt" or src[3:] not in literal_frames or (sl,src) not in specs or (tl,tgt) not in specs:continue
  verb,other=specs[sl,src][0],specs[tl,tgt][0]
  initial=set(objects.split(","))
  allowed_classes=set()
  for name in initial:
   nid=src[:3]+name
   if (sl,nid) not in specs:continue
   noun=specs[sl,nid][0]
   cl=typed_noun_class(sl,noun)
   if cl and cl not in {"person","animal","body"}:allowed_classes.add(cl)
  if not allowed_classes:continue
  accepted=set(initial)
  for noun in sorted(ud_objects[sl][verb]):
   edges=typed_noun_edges[sl,noun]
   if len(edges)!=1:continue
   ns,nt,_,translated,cl=next(iter(edges))
   if ns[3:] in accepted or cl not in allowed_classes:continue
   if translated not in ud_objects[tl][other]:continue
   # Require complete semantic coverage even for a previously curated
   # nominal: the new combination itself is not manually reviewed.
   ss=supplemental_senses(sl,noun,"n");ts=supplemental_senses(tl,translated,"n")
   if not ss or not ss<=ts:continue
   if {noun_classes.get(x) for x in ss|ts}!={cl}:continue
   left=sorted(ud_object_sources[sl,verb,noun]);right=sorted(ud_object_sources[tl,other,translated])
   if not left or not right:continue
   accepted.add(ns[3:])
   curated_object_evidence.append({"row":[sl,src,ns,tgt,nt],"source_verb":verb,"target_verb":other,
     "source_noun":noun,"target_noun":translated,"shared_synsets":sorted(ss),"semantic_class":cl,
     "source_corpora":left,"target_corpora":right,"scope":"authored literal predicate with exact bilingual object evidence","quality":"UNREVIEWED"})
  if accepted!=initial:kept[idx]=(sl,src,tl,tgt,sp,tp,",".join(sorted(accepted)))
 morph_stats["curated_literal_object_extensions"]=dict(collections.Counter(x["row"][0] for x in curated_object_evidence))
 # Admit a semantic class only for a unique shared noun synset. A
 # missing class or conflicting transfer never permits an arbitrary object.
 class_rows=set()
 noun_map_keys={(r[0],r[1]) for r in kept if r[4]=="noun"}
 for ev in evidence:
  l=ev["source_language"];src=ev["source_id"];syn=ev.get("shared_synsets",[])
  if len(syn)==1 and syn[0] in noun_classes and (l,src) in noun_map_keys:
   class_rows.add((l,src,noun_classes[syn[0]]))
  elif ev.get("exact_abstract_class") and (l,src) in noun_map_keys:
   class_rows.add((l,src,ev["exact_abstract_class"]))
  elif ("_wnp_" in src or "_wnctx_" in src or "_wncell_" in src or "_wnalias_" in src or "_wnudcell_" in src) and len(syn)>1 and (l,src) in noun_map_keys:
   classes={noun_classes.get(x) for x in syn}
   # Abstract sense-cover nouns have no physical argument class.
   # Preserve that missing class rather than widening a frame.
   if len(classes)==1 and None not in classes and "person" not in classes:
    class_rows.add((l,src,next(iter(classes))))
 valid_classes={"artifact","food","plant","animal","object","person","location","body","act","attribute","cognition","communication","event","feeling","motive","phenomenon","process","quantity","relation","shape","state","substance","time"}
 class_policy=list(auto_class_policy);mapped={(r[0],r[1]):r for r in kept}
 for l,src,classes in rows(HERE/"argument-classes.tsv",3):
  vals=classes.split(",")
  assert vals and len(vals)==len(set(vals)) and set(vals)<=valid_classes
  if (l,src) not in mapped:continue
  assert mapped[l,src][4] in ("vt","vp")
  class_policy.append((l,src,",".join(sorted(vals))))
 assert len({r[:2] for r in class_policy})==len(class_policy)
 # Extend automatic predicate subject slots only by independent
 # positive subject witnesses in BOTH languages and a unique existing
 # directional noun mapping. No inference of subject animacy from an
 # unconstrained English frame, and no contextual-verb extrapolation.
 subject_rows=set(role_subject_rows);subject_evidence=[{"row":r["row"],"source_verb":r["source_verb"],"target_verb":r["target_verb"],"role_graph":r,"quality":"UNREVIEWED"} for r in role_graph if r["role"]=="subj"]
 by_id={(ev["source_language"],ev["source_id"]):ev for ev in evidence if "source_lemma" in ev and "target_lemma" in ev}
 subject_nouns={l:collections.defaultdict(set) for l in ("es","pt-BR")}
 for sl,src,tl,tgt,sp,tp,_ in kept:
  if sp!="noun" or tp!="noun" or "_wnctx_" in src or "_wnctx_" in tgt or "_wnobjctx_" in src or "_wnobjctx_" in tgt:continue
  ev=by_id.get((sl,src))
  if not ev:continue
  lemma,target=ev["source_lemma"],ev["target_lemma"]
  ss=wn_data[sl].get((lemma,"n"),set());ts=wn_data[tl].get((target,"n"),set())
  if (sl,src) in specs and (tl,tgt) in specs:
   # Explicitly curated identities are permitted only with a reciprocal
   # noun mapping, not a new automatic synonym.
   reverse=mapped.get((tl,tgt))
   if not reverse or reverse[3]!=src:continue
  elif not ss or ss!=ts:continue
  subject_nouns[sl][lemma].add((src,tgt,target))
 for sl,src,tl,tgt,sp,tp,_ in kept:
  if sp not in ("vi","vt") or sp!=tp or not src[3:].startswith(("framev_","framet_")) or "udctx_" in src:continue
  ev=by_id.get((sl,src))
  if not ev:continue
  verb,target=ev["source_lemma"],ev["target_lemma"]
  for noun in sorted(ud_subjects[sl][verb,sp]):
   links=subject_nouns[sl][noun]
   if len(links)!=1:continue
   ns,nt,noun_target=next(iter(links))
   if noun_target not in ud_subjects[tl][target,tp]:continue
   row=(sl,src,ns,tgt,nt)
   if row in subject_rows:continue
   subject_rows.add(row)
   subject_evidence.append({"row":list(row),"source_verb":verb,"target_verb":target,
       "source_subject":noun,"target_subject":noun_target,
       "source_corpora":sorted(ud_subject_sources[sl,verb,sp,noun]),
       "target_corpora":sorted(ud_subject_sources[tl,target,tp,noun_target]),
       "quality":"UNREVIEWED","scope":"explicit nominal subject, same independently observed finite valency"})
 # Reuse semantic identity rather than requiring the same surface
 # synonym on both sides of a corpus observation. Complete source
 # and target verb senses and equivalent noun senses are mandatory.
 for sl,src,tl,tgt,sp,tp,_ in kept:
  if sp not in ("vi","vt") or sp!=tp or not src[3:].startswith(("framev_","framet_")) or "udctx_" in src:continue
  ev=by_id.get((sl,src))
  if not ev:continue
  verb,target=ev["source_lemma"],ev["target_lemma"]
  ss=wn_data[sl].get((verb,"v"),set());ts=wn_data[tl].get((target,"v"),set())
  if not ss or ss!=ts or not ss<=(possible_iv if sp=="vi" else possible_vt):continue
  for q in exact_slot_pairs(sl,tl,verb,target,"subj",sp):
   row=(sl,src,q["source_id"],tgt,q["target_id"])
   if row in subject_rows:continue
   subject_rows.add(row)
   subject_evidence.append({"row":list(row),"source_verb":verb,"target_verb":target,
      "exact_sense_slot":q,"quality":"UNREVIEWED","scope":"explicit equivalent nominal subject, independently observed same finite valency"})
   slot_counts[sl+"/new_subject_slots"]+=1
 morph_stats["exact_sense_argument_alignment"]["admitted"]=dict(slot_counts)
 # Compose independently admitted nominal identities with pure
 # generic human-subject predicate frames. Separate human identity from
 # arbitrary source corpus word overlap. Preserve the exact-slot rules.
 human_core_ids={"person","friend","friend_f","child","girl","boy","teacher","teacher_f","doctor","doctor_f","student","mother","father","sister","brother","baby","man","woman"}
 class_subject_evidence=[]
 qualified={(row[0],row[1]) for row in human_role_rows}
 # Type-level grammatical evidence is independent of the lexical verb.
 # Requiring an identical rare verb+subject pair in each unrelated UD
 # treebank prevents the generic argument rule from ever being used.
 # Verify human nominal subjects in complete active finite core clauses
 # in each language, separately for intransitives and transitives.
 subject_type_witnesses=collections.defaultdict(list)
 for (l,v,kind,noun,obj),corpora in sorted(joint_observed.items()):
  if kind!="noun":continue
  senses=supplemental_senses(l,noun,"n")
  if not senses or {noun_classes.get(x) for x in senses}!={"person"}:continue
  pos="vi" if obj=="-" else "vt"
  subject_type_witnesses[l,pos].append({"verb":v,"subject":noun,"object":obj,"corpora":sorted(corpora)})
 def human_type_support(l,pos):
  ev=subject_type_witnesses[l,pos]
  if len({x["verb"] for x in ev})<2 or len({x["subject"] for x in ev})<2:return []
  # Stable evidence sample, never a translation ranking.
  return ev[:32]
 for sl,src,tl,tgt,sp,tp,_ in kept:
  if sp!=tp or sp not in {"vi","vt"} or not src[3:].startswith(("framev_","framet_")) or any(k in src for k in ("udctx_","rolegraph_","joint_")):continue
  ev=by_id.get((sl,src))
  if not ev:continue
  lex,other=ev["source_lemma"],ev["target_lemma"]
  ss=set(ev.get("shared_synsets",[]))
  source_documented=set(wn_data[sl].get((lex,"v"),()))
  target_documented=set(wn_data[tl].get((other,"v"),()))
  # Do not promote context-scoped predicates or partial source sense
  # covers. Existing explicit personal-pronoun valency is preserved.
  # Additional target senses cannot alter the admitted source meaning.
  if not ss or ss!=source_documented or not ss<=target_documented:continue
  if sp=="vi":
   if not all(s in verb_frames and 2 in verb_frames[s] for s in ss):continue
  elif not all(s in transitive_frames for s in ss):continue
  left=human_type_support(sl,sp);right=human_type_support(tl,tp)
  if not left or not right:continue
  for l,ns,dest,nt,np,npt,_ in kept:
   if l!=sl or dest!=tl or np!=npt or np!="noun":continue
   if not ((ns[3:] in human_core_ids and nt[3:] in human_core_ids) or (l,ns) in qualified):continue
   row=(sl,src,ns,tgt,nt)
   if row in subject_rows:continue
   subject_rows.add(row)
   class_subject_evidence.append({"row":list(row),"source_verb":lex,"target_verb":other,"source_type_witnesses":left,"target_type_witnesses":right,"shared_synsets":sorted(ss),"scope":"productive generic human subject; full source lexical cover, existing pure predicate frame, independently attested grammatical type substitution; UNREVIEWED"})
 subject_evidence.extend(class_subject_evidence)
 morph_stats["productive_human_subject_permissions"]=dict(collections.Counter(e["row"][0] for e in class_subject_evidence))
 morph_stats["independent_nominal_subject_frames"]=dict(collections.Counter(r[0]+"/"+mapped[r[0],r[1]][4] for r in subject_rows))
 # Directional prenominal adjective composition: a noun/adj pair
 # is permitted only if both languages independently attest the same
 # syntactic order, both directional lexical identities are unscoped,
 # and the adjective's complete documented senses are equal.
 # No assumption that all adjectives can move across the noun.
 pre_observed=collections.defaultdict(set)
 for l,key in (("es","ud-es-train"),("es","ud-es-ancora-train"),("pt-BR","ud-pt-train"),("pt-BR","ud-pt-porttinari-train")):
  with (a.cache/key).open(encoding="utf-8") as source:
   for noun,adj in ud_prenominal_adjective_pairs(source):pre_observed[l,noun,adj].add(key)
 assert ud_prenominal_adjective_pairs([
  "1\tun\tun\tDET\t_\t_\t3\tdet\t_\t_",
  "2\tnuevo\tnuevo\tADJ\t_\t_\t3\tamod\t_\t_",
  "3\tlibro\tlibro\tNOUN\t_\t_\t0\troot\t_\t_"])=={("libro","nuevo")}
 mapped_lemmas=collections.defaultdict(set)
 for sl,src,tl,tgt,sp,tp,_ in kept:
  if sp!=tp or sp not in ("noun","adj") or "_wnctx_" in src or "_wnobjctx_" in src or "_wnctx_" in tgt or "_wnobjctx_" in tgt:continue
  ev=by_id.get((sl,src))
  if not ev:continue
  lex,other=ev["source_lemma"].casefold(),ev["target_lemma"].casefold()
  short="n" if sp=="noun" else "a"
  ss=wn_data[sl].get((lex,short),set());ts=wn_data[tl].get((other,short),set())
  if not ss or ss!=ts:continue
  if sp=="noun" and any(noun_classes.get(x) in ("person","animal") for x in ss):continue
  mapped_lemmas[sl,lex,sp].add((src,tgt,other))
 pre_frames=set();pre_evidence=[]
 for (sl,noun,adj),witnesses in sorted(pre_observed.items()):
  tl="pt-BR" if sl=="es" else "es"
  ns=mapped_lemmas[sl,noun,"noun"];ads=mapped_lemmas[sl,adj,"adj"]
  if len(ns)!=1 or len(ads)!=1:continue
  n,nt,other=next(iter(ns));ad,adt,other_adj=next(iter(ads))
  target_witness=pre_observed.get((tl,other,other_adj))
  if not target_witness:continue
  row=(sl,n,ad,nt,adt)
  if row in pre_frames:continue
  pre_frames.add(row)
  pre_evidence.append({"row":list(row),"source_lemma_pair":[noun,adj],"target_lemma_pair":[other,other_adj],
   "source_corpora":sorted(witnesses),"target_corpora":sorted(target_witness),
   "scope":"contiguous prenominal amod, same position and complete lexical sense inventories","quality":"UNREVIEWED"})
 # Authored prenominal frame for the film/new collocation in both
 # directions, gated on all four curated senses.
 for row,src_pair,tgt_pair in (
   (("es","es_film","es_new","pt_film","pt_new"),["película","nueva"],["filme","novo"]),
   (("pt-BR","pt_film","pt_new","es_film","es_new"),["filme","novo"],["película","nueva"])):
  sl,n,ad,nt,adt=row
  tl="pt-BR" if sl=="es" else "es"
  if (sl,n) not in specs or (tl,nt) not in specs or (sl,ad) not in specs or (tl,adt) not in specs:continue
  if row in pre_frames:continue
  pre_frames.add(row)
  pre_evidence.append({"row":list(row),"source_lemma_pair":src_pair,"target_lemma_pair":tgt_pair,
   "source_corpora":[],"target_corpora":[],"scope":"authored prenominal collocation (new film); UNREVIEWED"})
 morph_stats["attested_lexical_prenominal_frames"]=dict(collections.Counter(row[0] for row in pre_frames))
 # Independently witnessed de complements, with complete directional
 # lexical coverage and matching grammatical definiteness on both sides.
 de_observed=collections.defaultdict(set)
 for l,key in (("es","ud-es-train"),("es","ud-es-ancora-train"),("pt-BR","ud-pt-train"),("pt-BR","ud-pt-porttinari-train")):
  with (a.cache/key).open(encoding="utf-8") as source:
   for head,dep,mode in ud_nominal_de_relations(source):de_observed[l,head,dep,mode].add(key)
 de_index=collections.defaultdict(set)
 for sl,src,tl,tgt,sp,tp,_ in kept:
  if sp!=tp or sp!="noun" or any(x in src or x in tgt for x in ("_wnctx_","_wnobjctx_")):continue
  ev=by_id.get((sl,src))
  if not ev:continue
  lex,other=ev["source_lemma"].casefold(),ev["target_lemma"].casefold()
  ss=wn_data[sl].get((lex,"n"),set());ts=wn_data[tl].get((other,"n"),set())
  curated=(sl,src) in specs and (tl,tgt) in specs
  if not curated and (not ss or not ss<=ts or set(ev.get("shared_synsets",[]))!=ss):continue
  if not curated and any(noun_classes.get(x) in {None,"person","animal"} for x in ss|ts):continue
  de_index[sl,lex].add((src,tgt,other))
 de_frames=set();de_evidence=[]
 for (sl,head,dep,mode),sources in sorted(de_observed.items()):
  tl="pt-BR" if sl=="es" else "es"
  heads=de_index[sl,head];deps=de_index[sl,dep]
  if len(heads)!=1 or len(deps)!=1:continue
  hid,ht,other_head=next(iter(heads));did,dt,other_dep=next(iter(deps))
  target_sources=de_observed.get((tl,other_head,other_dep,mode))
  if not target_sources:continue
  row=(sl,hid,did,mode,ht,dt)
  if row in de_frames:continue
  de_frames.add(row)
  de_evidence.append({"row":list(row),"source_lemmas":[head,dep],"target_lemmas":[other_head,other_dep],
   "source_corpora":sorted(sources),"target_corpora":sorted(target_sources),
   "scope":"independently observed nominal de complement with matching definiteness and preserved lexical identities; UNREVIEWED"})
 # Authored measure-noun de complements: a container glass plus a
 # bare liquid substance (vasos de agua). All four senses must be
 # curated authored rows; nothing is inferred for other pairs.
 for row,src_lemmas,tgt_lemmas in (
   (("es","es_glass","es_water","bare","pt_glass","pt_water"),["vaso","agua"],["copo","água"]),
   (("pt-BR","pt_glass","pt_water","bare","es_glass","es_water"),["copo","água"],["vaso","agua"]),
   (("es","es_orphan","es_war","def","pt_orphan","pt_war"),["huérfano","guerra"],["órfão","guerra"]),
   (("es","es_orphan","es_war","bare","pt_orphan","pt_war"),["huérfano","guerra"],["órfão","guerra"]),
   (("pt-BR","pt_orphan","pt_war","def","es_orphan","es_war"),["órfão","guerra"],["huérfano","guerra"]),
   (("pt-BR","pt_orphan","pt_war","bare","es_orphan","es_war"),["órfão","guerra"],["huérfano","guerra"]),
   (("es","es_crystal","es_clock","def","pt_crystal","pt_clock"),["cristal","reloj"],["vidro","relógio"]),
   (("es","es_crystal","es_clock","poss","pt_crystal","pt_clock"),["cristal","reloj"],["vidro","relógio"]),
   (("pt-BR","pt_crystal","pt_clock","def","es_crystal","es_clock"),["vidro","relógio"],["cristal","reloj"]),
   (("pt-BR","pt_crystal","pt_clock","poss","es_crystal","es_clock"),["vidro","relógio"],["cristal","reloj"]),
   (("es","es_dead","es_hunger","bare","pt_dead","pt_hunger"),["muerto","hambre"],["morto","fome"]),
   (("pt-BR","pt_dead","pt_hunger","bare","es_dead","es_hunger"),["morto","fome"],["muerto","hambre"])):
  sl,hid,did,mode,ht,dt=row
  tl="pt-BR" if sl=="es" else "es"
  if (sl,hid) not in specs or (tl,ht) not in specs or (sl,did) not in specs or (tl,dt) not in specs:continue
  if row in de_frames:continue
  de_frames.add(row)
  de_evidence.append({"row":list(row),"source_lemmas":src_lemmas,"target_lemmas":tgt_lemmas,"source_corpora":[],"target_corpora":[],"scope":"authored nominal de complement; UNREVIEWED"})
 morph_stats["directional_nominal_de_frames"]=dict(collections.Counter(row[0]+"/"+row[3] for row in de_frames))
 # First-person omission is a grammatical realization of an already
 # licensed speaker role, not a new predicate sense. Certify source
 # feature uniqueness against the ENTIRE pinned morphology sources,
 # including lemmas excluded from the runtime. A missing reading or a
 # competing tense/person/mood/lemma never supplies permission.
 first_person_records=[];first_person_counts=collections.Counter()
 first_person_cells=collections.defaultdict(set)
 first_person_loaded=collections.defaultdict(set)
 for l,i,pos,p,n,g,tense,surface in formset:
  if pos in {"vi","vt","vc","vp","vcl","aux"}:
   first_person_loaded[l,surface.casefold()].add((i,pos,p,n,tense))
   first_person_cells[l,i,pos,p,n,tense].add(surface)
 first_person_candidates={}
 for sl,src,tl,tgt,sp,tp,_ in kept:
  if sp!=tp or sp not in {"vi","vt"} or not src[3:].startswith(("framev_","framet_")) or any(k in src for k in ("udctx_","rolegraph_","joint_","synslot_")):continue
  ev=by_id.get((sl,src))
  if not ev:continue
  lex,other=ev["source_lemma"],ev["target_lemma"]
  ss=set(ev.get("shared_synsets",[]))
  if not ss or ss!=set(wn_data[sl].get((lex,"v"),())) or not ss<=set(wn_data[tl].get((other,"v"),())):continue
  if sp=="vi" and not all(x in verb_frames and 2 in verb_frames[x] for x in ss):continue
  if sp=="vt" and not all(x in transitive_frames for x in ss):continue
  if not human_type_support(sl,sp) or not human_type_support(tl,tp):continue
  for n in ("sg","pl"):
   for tense in ("present","past","future"):
    sv=first_person_cells[sl,src,sp,"1",n,tense]
    tv=first_person_cells[tl,tgt,tp,"1",n,tense]
    if len(sv)!=1 or len(tv)!=1:continue
    surface=next(iter(sv));target=next(iter(tv))
    if not surface.isalpha() or not target.isalpha():continue
    if first_person_loaded[sl,surface.casefold()]!={(src,sp,"1",n,tense)}:continue
    if surface.casefold() in imperatives[sl]:continue
    first_person_candidates[sl,surface.casefold()]=(sl,src,tl,tgt,sp,lex,other,n,tense,surface,target)
 def unambiguous_unimorph_first(tags):
  fs=set(tags.split(";"))
  if not {"V","IND","1"}<=fs or fs&{"2","3","IMP","SBJV","COND","NFIN","V.PTCP","V.CVB","PRF","FORM","N","ADJ"}:return None
  number=fs&{"SG","PL"}
  if len(number)!=1:return None
  if "PRS" in fs and not fs&{"PST","FUT"}:tense="present"
  elif {"PST","PFV"}<=fs and not fs&{"PRS","FUT","IPFV"}:tense="past"
  elif "FUT" in fs and not fs&{"PST","PRS"}:tense="future"
  else:return None
  return next(iter(number)).lower(),tense
 def unambiguous_portilex_first(tags):
  try:fs=dict(x.split("=",1) for x in tags.split("|"))
  except ValueError:return None
  if fs.get("VerbForm")!="Fin" or fs.get("Person")!="1" or fs.get("Mood")!="Ind":return None
  n={"Sing":"sg","Plur":"pl"}.get(fs.get("Number"));tense={"Pres":"present","Past":"past","Fut":"future"}.get(fs.get("Tense"))
  return (n,tense) if n and tense else None
 first_person_attest=collections.defaultdict(set);first_person_conflicts=collections.defaultdict(set)
 for sl,key,fmt in (("es","spa","uni"),("es","spa-historical","uni"),("pt-BR","por","uni"),("pt-BR","portilex-verbs","pt"),("pt-BR","portilex-aux","pt")):
  with (a.cache/key).open(encoding="utf-8") as source:
   for line in source:
    fields=line.rstrip("\r\n").split("\t")
    if len(fields)!=3:continue
    lemma,surface,tags=fields if fmt=="uni" else (fields[1],fields[0],fields[2])
    lookup=(sl,norm(surface).casefold());candidate=first_person_candidates.get(lookup)
    if not candidate:continue
    n,tense=candidate[7:9]
    features=unambiguous_unimorph_first(tags) if fmt=="uni" else unambiguous_portilex_first(tags)
    if norm(lemma).casefold()==candidate[5] and features==(n,tense):
     first_person_attest[lookup].add(key)
    else:first_person_conflicts[lookup].add((key,norm(lemma).casefold(),tags))
 for lookup,row in sorted(first_person_candidates.items()):
  sl,src,tl,tgt,sp,lex,other,n,tense,surface,target=row
  witnesses=first_person_attest[lookup]
  if first_person_conflicts[lookup] or not witnesses or (sl=="pt-BR" and not witnesses&{"portilex-verbs","portilex-aux"}):
   first_person_counts[sl+"/withheld"]+=1;continue
  first_person_records.append({"row":[sl,src,tl,tgt,"1",n,tense,surface,target],
   "source_lemma":lex,"target_lemma":other,"source_morphology_sources":sorted(witnesses),
   "scope":"complete pure human valency; first person indicative; no conflicting attested morphology; UNREVIEWED"})
  first_person_counts[sl+"/admitted"]+=1
 morph_stats["certified_automatic_first_person"]=dict(first_person_counts)
 # Named languages are a typed lexical domain. CLDR supplies exact
 # language-code equivalence. Both training corpora must independently
 # attest the noun in a language-object role with masculine agreement.
 # Never infer a noun sense from an adjective alone.
 language_labels={l:language_names(a.cache/key) for l,key in (("es","cldr-es"),("pt-BR","cldr-pt"))}
 language_witnesses=collections.defaultdict(set)
 for l,key in (("es","ud-es-train"),("es","ud-es-ancora-train"),("pt-BR","ud-pt-train"),("pt-BR","ud-pt-porttinari-train")):
  with (a.cache/key).open(encoding="utf-8") as source:
   for label,role in language_object_evidence(source,l,set(language_labels[l].values())):language_witnesses[l,label,role].add(key)
 # Evidence is a product of language identity and typed grammatical
 # role, not corpus sentence templates. All admitted language names
 # have the same explicit object category, so a separately witnessed
 # language-selecting role may compose with any admitted name.
 language_records=[];roles=("speak_language","learn","study_obj")
 available_names={(r[0],r[-1].casefold()) for r in formset if r[2]=="noun"}
 for code in sorted(language_labels["es"].keys()&language_labels["pt-BR"].keys()):
  labels={l:language_labels[l][code] for l in language_labels}
  if any((l,label) in available_names for l,label in labels.items()):continue
  witnesses={l:{role:sorted(language_witnesses[l,label,role]) for role in roles if language_witnesses[l,label,role]} for l,label in labels.items()}
  if not all(witnesses.values()):continue
  ident="language_name_"+code
  add("es","es_"+ident,"noun","-","sg","m","-",labels["es"],"CLDR_language_code_and_UD_language_object")
  add("pt-BR","pt_"+ident,"noun","-","sg","m","-",labels["pt-BR"],"CLDR_language_code_and_UD_language_object")
  kept.extend([("es","es_"+ident,"pt-BR","pt_"+ident,"noun","noun","-"),("pt-BR","pt_"+ident,"es","es_"+ident,"noun","noun","-")])
  language_records.append({"id":ident,"language_code":code,"labels":labels,"role_witnesses":witnesses,"quality":"UNREVIEWED"})
 admitted_roles={role for role in roles if all(any(e["role_witnesses"][l].get(role) for e in language_records) for l in ("es","pt-BR"))}
 language_objects={e["id"] for e in language_records}
 if language_objects:
  for i,row in enumerate(kept):
   sl,src,tl,tgt,sp,tp,objects=row
   if sp==tp=="vt" and src[3:] in admitted_roles:
    kept[i]=(*row[:6],",".join(sorted(language_objects|({x for x in objects.split(",") if x!="-"}))))
  if "speak_language" in admitted_roles:
   for sl,tl,prefix,dest in (("es","pt-BR","es_","pt_"),("pt-BR","es","pt_","es_")):
    assert any(row[:6]==(sl,prefix+"speak",tl,dest+"speak","vi","vi") for row in kept)
    for row in sorted(formset):
     if row[0:3]!=(sl,prefix+"speak","vi"):continue
     add(sl,prefix+"speak_language","vt",*row[3:],"attested_speak_paradigm_language_valency")
    kept.append((sl,prefix+"speak_language",tl,dest+"speak_language","vt","vt",",".join(sorted(language_objects))))
 morph_stats["typed_language_domain"]={"names":len(language_records),"roles":sorted(admitted_roles)}
 # Late directional argument-domain compilation. Independent dictionary
 # evidence supplies the candidate target; semantic selection is a
 # complete partition of ALL documented readings under BOTH existing
 # predicate domains. Target-only generation identities never become
 # reverse source readings. No frozen/test text enters this compiler.
 generation_only=set();domain_records=[];domain_counts=collections.Counter()
 policy={(l,i):set(classes.split(",")) for l,i,classes in class_policy}
 active={(row[0],row[1]):row for row in kept}
 lex_evidence={(ev["source_language"],ev["source_id"]):ev for ev in evidence}
 original_surfaces={(l,surface.casefold()) for l,i,p,person,n,g,t,surface in formset}
 blocked_nouns={(l,lemma.casefold()) for (l,ident),(lemma,pos) in specs.items() if pos=="noun"}
 for (l,lex,pos),ids in inventory_ids.items():
  if pos=="noun" and ids:blocked_nouns.add((l,lex))
 for ev in evidence:
  row=active.get((ev["source_language"],ev["source_id"]))
  if row and row[4]=="noun" and ev.get("source_lemma"):
   blocked_nouns.add((row[0],ev["source_lemma"]));blocked_nouns.add((row[2],ev["target_lemma"]))
 domains=collections.defaultdict(list)
 safe_domain={"artifact","food","plant","object","location","act","attribute","cognition","communication","event","feeling","motive","phenomenon","process","quantity","relation","shape","state","substance","time"}
 for sl,src,tl,tgt,sp,tp,objects in kept:
  if sp!=tp or sp!="vt" or (sl,src) not in policy or (tl,tgt) not in policy:continue
  if any(k in src for k in ("udctx_","rolegraph_","joint_","synslot_")):continue
  ev=lex_evidence.get((sl,src))
  if not ev or not ev.get("source_lemma"):continue
  lex,other=ev["source_lemma"],ev["target_lemma"]
  left=policy[sl,src];right=policy[tl,tgt]
  if not left or not right or not (left|right)<=safe_domain:continue
  # Both independently attested grammatical domains must include a
  # positive object use. Their class witnesses are computed from all
  # documented noun senses, never from a frequency or best guess.
  def domain_observations(l,v,allowed):
   out=collections.defaultdict(list)
   for noun in sorted(ud_objects[l][v]):
    senses=supplemental_senses(l,noun,"n")
    cls={noun_classes.get(s) for s in senses}
    if len(cls)!=1 or not cls<=allowed:continue
    for k in cls:
     sources=ud_object_sources[l,v,noun]
     if sources:out[k].append({"lemma":noun,"sources":sorted(sources),"synsets":sorted(senses)})
   return out
  so=domain_observations(sl,lex,left);to=domain_observations(tl,other,right)
  common=so.keys()&to.keys()
  if not common:continue
  domains[sl].append((src,tgt,lex,other,left,right,so,to,set(common)))
 def domain_partition(senses,allowed):
  if not senses or any(noun_classes.get(s) not in safe_domain for s in senses):return set()
  return {s for s in senses if noun_classes[s] in allowed}
 # Positive, negative, and ambiguous partition tests are independent of
 # actual resource entries: a known class may exclude incompatible
 # readings, but unknown or unsupported types never become negative evidence.
 def unique_domain_candidate(candidates):
  return next(iter(candidates)) if len(candidates)==1 else None
 assert unique_domain_candidate({"one"})=="one"
 assert unique_domain_candidate({"one","two"}) is None
 assert unique_domain_candidate(set()) is None
 proposals=[]
 for (sl,lex),targets in sorted(contextual_consensus.items()):
  if (sl,lex) in blocked_nouns:continue
  tl="pt-BR" if sl=="es" else "es"
  ss=supplemental_senses(sl,lex,"n")
  if not ss or any(noun_classes.get(x) not in safe_domain for x in ss):continue
  sc=inventory_paradigms[sl].get((lex,"noun"),{})
  if not sc or len({g for g,n in sc})!=1 or not inventory_citation(lex,"noun",sc):continue
  # New source readings never alter a pre-existing analysis lattice.
  # At least one source cell must genuinely be previously unknown.
  sc={k:v for k,v in sc.items() if len(v)==1 and all((sl,x.casefold()) not in original_surfaces for x in v)}
  if not sc:continue
  lexical_targets={}
  for other,witnesses in sorted(targets.items()):
   ts=supplemental_senses(tl,other,"n")
   if not ts or any(noun_classes.get(x) not in safe_domain for x in ts):continue
   tc=inventory_paradigms[tl].get((other,"noun"),{})
   if not tc or len({g for g,n in tc})!=1 or not inventory_citation(other,"noun",tc):continue
   shared=nominal_cell_compatibility(sc,tc,"noun")
   if not shared:continue
   lexical_targets[other]=(ts,tc,shared,witnesses)
  if not lexical_targets:continue
  for src,tgt,verb,target_verb,left,right,so,to,common in domains[sl]:
   selected=domain_partition(ss,left)
   if not selected or not {noun_classes[x] for x in selected}<=common:continue
   possible=[]
   # Exact independently observed noun use on at least one side plus
   # independently attested same-class object roles on the other.
   for other,(ts,tc,shared,witnesses) in lexical_targets.items():
    dest=domain_partition(ts,right)
    if not selected<=dest:continue
    # No target-only domain sense may contradict the source class.
    if {noun_classes[x] for x in dest}!={noun_classes[x] for x in selected}:continue
    observed_left=sorted(ud_object_sources[sl,verb,lex])
    observed_right=sorted(ud_object_sources[tl,target_verb,other])
    if not observed_left and not observed_right:continue
    possible.append((other,tc,shared,witnesses,dest,observed_left,observed_right))
   if len(possible)!=1:
    if possible:domain_counts[sl+"/ambiguous_context"]+=1
    continue
   other,tc,shared,witnesses,dest,ol,orr=possible[0]
   proposals.append((sl,lex,tl,other,src,tgt,sc,tc,shared,selected,dest,witnesses,ol,orr,so,to))
 # Multiple proposed source lemmas may share an unknown surface; do
 # not silently choose one. Different senses of the SAME source lemma
 # remain explicit context-scoped candidates.
 source_claims=collections.defaultdict(set)
 for sl,lex,tl,other,src,tgt,sc,tc,shared,*_ in proposals:
  for (g,n),values in sc.items():
   if n in shared:
    for surface in values:source_claims[sl,surface].add(lex)
 grouped=collections.defaultdict(list)
 for row in proposals:grouped[row[:4]].append(row)
 for (sl,lex,tl,other),plans in sorted(grouped.items()):
  src=("es_" if sl=="es" else "pt_")+"wnobjctx_domain_"+digest((sl+"|"+lex+"|"+other).encode())[:20]
  tgt=("es_" if tl=="es" else "pt_")+"target_domain_"+digest((tl+"|"+other).encode())[:20]
  used=set()
  for row in plans:
   _,_,_,_,verb,target_verb,sc,tc,shared,selected,dest,witnesses,ol,orr,so,to=row
   usable={n for (g,n),v in sc.items() if n in shared and all(source_claims[sl,s]=={lex} for s in v)}
   if not usable:continue
   # Target forms are generation-only and a stable ID can be reused
   # by distinct source lemmas. Canonical morphology cannot change.
   if (sl,src) not in active and len(formset)+len(sc)+len(tc)>=95000:continue
   for (g,n),values in sorted(sc.items()):
    if n in usable:
     for surface in sorted(values):add(sl,src,"noun","-",n,g,"-",surface,"attested_contextual_domain_source_cell")
   for (g,n),values in sorted(tc.items()):
    if n in usable:
     for surface in sorted(values):add(tl,tgt,"noun","-",n,g,"-",surface,"attested_contextual_domain_target_cell")
   generation_only.add((tl,tgt))
   frame=(sl,src,verb,tgt,target_verb)
   if frame in exact_object_rows:continue
   exact_object_rows.add(frame);used.update(selected)
   domain_records.append({"row":list(frame),"source_lemma":lex,"target_lemma":other,
    "covered_synsets":sorted(selected),"target_context_synsets":sorted(dest),
    "source_documented_synsets":sorted(supplemental_senses(sl,lex,"n")),
    "target_documented_synsets":sorted(supplemental_senses(tl,other,"n")),
    "source_exact_object_corpora":ol,"target_exact_object_corpora":orr,
    "source_class_witnesses":{k:so[k][:16] for k in sorted({noun_classes[x] for x in selected})},
    "target_class_witnesses":{k:to[k][:16] for k in sorted({noun_classes[x] for x in selected})},
    "dictionary_witnesses":witnesses,"shared_number_cells":sorted(usable),"quality":"UNREVIEWED"})
  if used:
   row=(sl,src,tl,tgt,"noun","noun","-")
   kept.append(row);active[sl,src]=row
   evidence.append({"source_language":sl,"source_id":src,"target_id":tgt,"source_lemma":lex,"target_lemma":other,
    "shared_synsets":sorted(used),"scope":"directional predicate-domain partition; independent dictionaries and bilingual grammatical role witnesses; UNREVIEWED"})
   domain_counts[sl+"/new_source_identities"]+=1
 morph_stats["contextual_argument_domain"]={"selection":dict(domain_counts),"frames":len(domain_records),"generation_only_identities":len(generation_only)}
 assert not any(key in active for key in generation_only)
 # Complete independently attested feature cells of EXISTING directional
 # identities. Distinguish canonical generation from analysis-only
 # variants. An alternative source spelling must never make a formerly
 # unique target realization ambiguous.
 closure_cells=collections.defaultdict(lambda:collections.defaultdict(set))
 closure_surface=collections.defaultdict(set)
 for l,i,pos,p,n,g,t,surface in formset:
  closure_cells[l,i,pos][p,n,g,t].add(surface)
  if (l,i) not in generation_only:closure_surface[l,surface.casefold()].add((i,pos,p,n,g,t))
 closure_lemmas=collections.defaultdict(set);closure_ids=collections.defaultdict(set)
 for ev in evidence:
  row=active.get((ev["source_language"],ev["source_id"]))
  if not row or not ev.get("source_lemma") or not ev.get("target_lemma"):continue
  for l,i,pos,lemma in ((row[0],row[1],row[4],ev["source_lemma"]),(row[2],row[3],row[5],ev["target_lemma"])):
   closure_lemmas[l,i,pos].add(lemma);closure_ids[l,lemma,pos].add(i)
 scoped_markers=("wnobjctx_","wnctx_","rolegraph_","joint_","udctx_","synslot_","language_name_","target_domain_")
 closure_proposals=[];closure_counts=collections.Counter()
 # Build evidence indices once, rather than scanning the resource for
 # every compiled identity. All source records retain their feature keys.
 feature_index=collections.defaultdict(lambda:collections.defaultdict(lambda:collections.defaultdict(set)))
 for l in ("es","pt-BR"):
  for (lex,p,n,t),(surface,indices) in ap_morph[l]["finite"].items():
   if t in {"present","past","imperfect","future","conditional","subj_present"} and surface in verb_forms[l].get((lex,p,n,t),set()):
    feature_index[l,lex,"verb"][p,n,"-",t][surface].update(("Apertium_literal_finite_path","PortiLexicon-UD" if l=="pt-BR" else "UniMorph"))
  for (lex,pos,g,n),(surface,indices) in ap_morph[l]["nominal"].items():
   if surface in all_cells[l].get((lex,pos),{}).get((g,n),set()):
    feature_index[l,lex,pos]["-",n,g,"-"][surface].update(("Apertium_literal_nominal_path","PortiLexicon-UD" if l=="pt-BR" else "UniMorph"))
 for (l,lex,p,n,t),(surface,keys) in ud_finite_support.items():
  if t in {"present","past","imperfect","future","conditional","subj_present"}:
   feature_index[l,lex,"verb"][p,n,"-",t][surface].update(keys)
 for (l,lex,pos,g,n),(surface,keys) in ud_nominal_support.items():
  feature_index[l,lex,pos]["-",n,g,"-"][surface].update(keys)
 for sl,src,tl,tgt,sp,tp,_ in kept:
  if sp!=tp or sp not in {"noun","adj","vi","vt","vc","vp","vcl"} or any(x in src for x in scoped_markers):continue
  lemmas=closure_lemmas[sl,src,sp]
  if len(lemmas)!=1:continue
  lemma=next(iter(lemmas))
  if len(closure_ids[sl,lemma,sp])!=1:continue
  kind="verb" if sp.startswith("v") else sp
  for (p,n,g,tense),values in sorted(feature_index[sl,lemma,kind].items()):
   if len(values)!=1:continue
   surface,witnesses=next(iter(values.items()))
   if len(witnesses)<2 or not surface.isalpha() or closure_surface[sl,surface.casefold()]:continue
   cell=(p,n,g,tense);current=closure_cells[sl,src,sp][cell]
   if len(current)>1:continue
   # Finite person transfer uses subject identity. Brazilian third
   # person singular/plural may denote a formal second-person subject.
   # Require both target options when the source can express them.
   if kind=="verb":
    if p=="2" or (sl=="pt-BR" and p=="3" and n=="sg"):continue
    target_cells=[(p,n,"-",tense)]
   elif sp=="noun":
    # Common gender must not be inferred from an ambiguous paradigm.
    source_genders={k[2] for k,v in closure_cells[sl,src,sp].items() if v}
    target_genders={k[2] for k,v in closure_cells[tl,tgt,tp].items() if v}
    if source_genders!={g} or len(target_genders)!=1:continue
    target_cells=[("-",n,next(iter(target_genders)),"-")]
   else:target_cells=[cell]
   if any(len(closure_cells[tl,tgt,tp][k])!=1 for k in target_cells):continue
   if kind=="verb" and surface in imperatives[sl]:continue
   closure_proposals.append((sl,src,sp,lemma,cell,surface,sorted(witnesses),next(iter(current)) if current else "",tl,tgt))
 # The independent morphology inventory can contain other analyses of a
 # new spelling. Check the entire pinned source evidence, not only the
 # already-selected runtime lemmas. A different lemma or feature reading
 # vetoes admission; no first-match ordering is allowed.
 proposed_surfaces=collections.defaultdict(set)
 for l,i,pos,lemma,cell,surface,witnesses,canonical,tl,tgt in closure_proposals:
  proposed_surfaces[l,surface].add((lemma,"verb" if pos.startswith("v") else pos,cell))
 closure_conflicts=set()
 def raw_reading(kind,fields):
  if kind=="uni":
   lemma,surface,tags=fields;fs=set(tags.split(";"))
   if "N" in fs or "ADJ" in fs:
    pos="noun" if "N" in fs else "adj"
    gender=fs&{"MASC","FEM"};num=fs&{"SG","PL"}
    if len(gender)!=1 or len(num)!=1:return lemma,surface,pos,None
    return lemma,surface,pos,("-",next(iter(num)).lower(),"m" if "MASC" in gender else "f","-")
   if "V" not in fs or fs&{"IMP","NFIN","V.PTCP","V.CVB","PRF","FORM"}:return lemma,surface,"other",None
   p=fs&{"1","2","3"};n=fs&{"SG","PL"}
   if len(p)!=1 or len(n)!=1:return lemma,surface,"verb",None
   t="conditional" if "COND" in fs and not fs&{"IND","SBJV"} else "subj_present" if {"SBJV","PRS"}<=fs and not fs&{"IND","PST","FUT"} else "present" if {"IND","PRS"}<=fs and not fs&{"SBJV","PST","FUT"} else "past" if {"IND","PST","PFV"}<=fs and "IPFV" not in fs else "imperfect" if {"IND","PST","IPFV"}<=fs and "PFV" not in fs else "future" if {"IND","FUT"}<=fs and "PST" not in fs else None
   return lemma,surface,"verb",(next(iter(p)),next(iter(n)).lower(),"-",t) if t else None
  surface,lemma,tags=fields
  try:fs=dict(x.split("=",1) for x in tags.split("|"))
  except ValueError:return lemma,surface,kind,None
  n={"Sing":"sg","Plur":"pl"}.get(fs.get("Number"))
  if kind in {"noun","adj"}:
   g={"Masc":"m","Fem":"f"}.get(fs.get("Gender"))
   return lemma,surface,kind,("-",n,g,"-") if n and g and set(fs)=={"Gender","Number"} else None
  p=fs.get("Person");m=fs.get("Mood");tt=fs.get("Tense")
  t="conditional" if m=="Cnd" else "subj_present" if m=="Sub" and tt=="Pres" else {"Pres":"present","Past":"past","Imp":"imperfect","Fut":"future"}.get(tt) if m=="Ind" else None
  return lemma,surface,"verb",(p,n,"-",t) if fs.get("VerbForm")=="Fin" and p and n and t else None
 for l,key,kind in (("es","spa","uni"),("es","spa-historical","uni"),("pt-BR","por","uni"),("pt-BR","portilex-verbs","verb"),("pt-BR","portilex-aux","verb"),("pt-BR","portilex-nouns","noun"),("pt-BR","portilex-adjectives","adj")):
  with (a.cache/key).open(encoding="utf-8") as source:
   for line in source:
    fields=line.rstrip("\r\n").split("\t")
    if len(fields)!=3:continue
    surface=norm(fields[1 if kind=="uni" else 0]).casefold()
    if (l,surface) not in proposed_surfaces:continue
    lemma,_,pos,cell=raw_reading(kind,fields)
    if proposed_surfaces[l,surface]!={(norm(lemma).casefold(),pos,cell)}:closure_conflicts.add((l,surface))
 closure_claims=collections.defaultdict(set)
 for l,i,pos,lemma,cell,surface,witnesses,canonical,tl,tgt in closure_proposals:
  closure_claims[l,surface].add((i,pos,cell))
 closure_alias_records=[];closure_records=[]
 for l,i,pos,lemma,cell,surface,witnesses,canonical,tl,tgt in sorted(closure_proposals):
  if (l,surface) in closure_conflicts or len(closure_claims[l,surface])!=1 or len(proposed_surfaces[l,surface])!=1:
   closure_counts[l+"/ambiguous_surface"]+=1;continue
  p,n,g,t=cell
  if len(formset)+len(closure_alias_records)>=99000:break
  row=(l,i,pos,p,n,g,t,surface)
  ev={"row":list(row),"lemma":lemma,"target_language":tl,"target_id":tgt,"sources":witnesses,
      "canonical":canonical or surface,"quality":"UNREVIEWED"}
  if canonical:
   closure_alias_records.append(ev);closure_counts[l+"/analysis_only_variant"]+=1
  else:
   add(*row,"independently_corroborated_directional_feature_closure")
   closure_records.append(ev);closure_counts[l+"/missing_cell"]+=1
 morph_stats["directional_feature_closure"]=dict(closure_counts)
 # Verify every mapping again after expansion, uniqueness and shape.
 seen_maps=set();available={(r[0],r[1],r[2]) for r in formset}
 for sl,src,tl,tgt,sp,tp,objects in kept:
  assert (sl,src) not in seen_maps and (sl,src,sp) in available and (tl,tgt,tp) in available
  seen_maps.add((sl,src))
 assert len(formset)<100000, "runtime form budget"
 # Data content remains deterministic, sorted, no timestamps.
 def write(name,data): (a.out/name).write_text(data,encoding="utf-8",newline="\n")
 write("direct-speech.tsv","explicit_reporting_clause_and_balanced_quote\t1\n")
 write("written-boundaries.tsv","atomic_declarative_parataxis\t1\n")
 write("passage-segmentation.tsv","atomic_terminal_boundaries\t1\n")
 write("cardinal-phrases.tsv","ascii_integer_nominal\t1\n")
 write("written-large-cardinals.tsv","compositional_hundreds_thousands\t1\n")
 write("composed-passives.tsv","modal_ser_passive\t1\n")
 write("perfect-copular-evidence.json",json.dumps(perfect_copula_evidence,ensure_ascii=False,sort_keys=True,indent=2)+"\n")
 write("perfect-copular.tsv","".join("\t".join((e["language"],e["identity"],e["surface"]))+"\n" for e in sorted(perfect_copula_evidence,key=lambda e:(e["language"],e["identity"]))))
 write("threshold-quantities.tsv","strict_integer_bound_nominal\t1\n")
 write("multiword-linkage.tsv","typed_causal_and_concessive_spans\t1\n")
 write("postposed-subjects.tsv","explicit_intransitive_postposed_nominal\t1\n")
 write("multiword-linkage-evidence.json",json.dumps([
  {"es":es,"pt-BR":pt,"source":"apertium-bilingual","entry_indices":v,
   "scope":"explicit literal bidirectional conjunction; nonasserted concession requires present subjunctive"}
  for (es,pt),v in sorted(linkage_witnesses.items())],ensure_ascii=False,sort_keys=True,indent=2)+"\n")
 write("exact-numeric.tsv","exact_locale_decimal_and_grouped_integer\t1\n")
 write("indefinite-pronouns.tsv","typed_indefinite_quantification\t1\n")
 write("demonstrative-composition.tsv","typed_deictic_reference_and_fused_prepositions\t1\n")
 write("language-domain.tsv","typed_named_language_objects\t1\n")
 write("language-domain-evidence.json",json.dumps({"names":language_records,"roles":sorted(admitted_roles)},ensure_ascii=False,sort_keys=True,indent=2)+"\n")
 write("demonstrative-composition-evidence.json",json.dumps({"method":"original closed-class grammar, no imported sentence examples or learned parameters","sources":[{"title":"RAE Nueva gramática de la lengua española (2009)","url":"https://www.rae.es/sites/default/files/Sala_prensa_Dosier_Gramatica_2009.pdf","scope":"neuter demonstratives"},{"title":"FUNAG Manual de Revisão","url":"https://funag.gov.br/manual/index.php?title=Pronomes_demonstrativos","scope":"Portuguese demonstrative reference"},{"title":"Acordo Ortográfico, Decreto 6.583/2008","url":"https://www.planalto.gov.br/ccivil_03/_ato2007-2010/2008/decreto/d6583.htm","scope":"Base XVIII de/em contractions"},{"title":"Centro Paula Souza, Crase","url":"https://etecibitinga.cps.sp.gov.br/crase/","scope":"a + aquele/aquela"}],"policy":"preserve written deictic distinctions, no inferred antecedents, no corpus examples reproduced"},ensure_ascii=False,sort_keys=True,indent=2)+"\n")
 write("clause-composition.tsv","explicit_temporal_conditional_nested\t1\n")
 write("clause-chart.tsv","bounded_complete_scope_chart\t1\n")
 write("temporal-relations.tsv","typed_nominal_temporal_landmark\t1\n")
 write("spatial-relations.tsv","typed_spatial_landmarks_and_binary_between\t1\n")
 write("shared-subject-coordination.tsv","contiguous_explicit_subject_and\t1\n")
 write("object-relative.tsv","nonhuman_direct_object_relative_gap\t1\n")
 write("object-np-relative.tsv","restrictive_relative_on_overt_object_np\t1\n")
 write("subject-relative.tsv","overt_subject_relative_gap\t1\n")
 write("fronted-location.tsv","comma_delimited_event_location\t1\n")
 write("adjunct-location.tsv","typed_location_and_adjunct_v1\t1\n")
 write("event-adjunct-chart.tsv","independent_event_modifier_composition\t1\n")
 write("inflected-locative-subject.tsv","unambiguous_first_person_locative\t1\n")
 # Original typed grammatical transformation. Published grammar
 # licenses the syntactic relation; pinned UD training evidence
 # records its independently annotated occurrences without text.
 def activity_witnesses(lines,lang):
  result=set();nodes={}
  def collect():
   children=collections.defaultdict(list)
   for row in nodes.values():
    if row[6].isdigit():children[int(row[6])].append(row)
   for i,head in nodes.items():
    if head[3]!="VERB" or norm(head[2]).casefold()!=("gustar" if lang=="es" else "gostar"):continue
    for dep in children[i]:
     if dep[3]!="VERB" or "VerbForm=Inf" not in dep[5]:continue
     if lang=="es" and dep[7].split(":")[0] in {"csubj","xcomp"}:
      result.add((dep[7],norm(dep[2]).casefold()))
     elif lang=="pt-BR" and dep[7].split(":")[0] in {"xcomp","ccomp","obl"}:
      if any(x[2]=="de" and x[7].split(":")[0] in {"mark","case"} for x in children[int(dep[0])]):
       result.add((dep[7],norm(dep[2]).casefold()))
  for line in lines:
   if not line.strip():collect();nodes={};continue
   if line.startswith("#"):continue
   row=line.rstrip("\r\n").split("\t")
   if len(row)==10 and row[0].isdigit():nodes[int(row[0])]=row
  collect();return result
 activity_evidence={}
 for lang,keys in (("es",("ud-es-train","ud-es-ancora-train")),("pt-BR",("ud-pt-train","ud-pt-porttinari-train"))):
  observations={}
  for key in keys:
   with (a.cache/key).open(encoding="utf-8") as f:observed=activity_witnesses(f,lang)
   if observed:observations[key]=[list(x) for x in sorted(observed)]
  activity_evidence[lang]=observations
 write("activity-complement.tsv","first_person_experiencer_controlled_activity\t1\n")
 write("activity-complement-evidence.json",json.dumps({"witnesses":activity_evidence,
  "sources":[{"title":"RAE/ASALE Nueva gramática, clases sintácticas de perífrasis","url":"https://temporalweb.asale.org/gramática/sintaxis/definición-características-fundamentales-de-las-perífrasis-verbales-clases-sintácticas-de-perífrasis","scope":"infinitival subject and dative experiencer"},
             {"title":"Ciberdúvidas, Gostar de fazer","url":"https://ciberduvidas.iscte-iul.pt/consultorio/perguntas/gostar-de-fazer/8443","scope":"de-governed infinitival complement"}],
  "scope":"first-person gustar dative experiencer with singular infinitival theme; gostar de subject-controlled infinitive; preserve embedded argument structure; UNREVIEWED"},ensure_ascii=False,sort_keys=True,indent=2)+"\n")
 write("passive-agents.tsv","explicit_eventive_passive_agent\t1\n")
 write("nominal-subject-frames.tsv","".join("\t".join(r)+"\n" for r in sorted(subject_rows)))
 write("speaker-role-frames.tsv","".join("\t".join(r)+"\n" for r in sorted(role_speaker_rows)))
 write("speaker-role-evidence.json",json.dumps(role_speaker_evidence,ensure_ascii=False,sort_keys=True,indent=2)+"\n")
 write("joint-core-frames.tsv","".join("\t".join(row)+"\n" for row in sorted(joint_rows)))
 write("ownpt-recovery-evidence.json",json.dumps(ownpt_recovered,ensure_ascii=False,sort_keys=True,indent=2)+"\n")
 write("joint-core-evidence.json",json.dumps(joint_evidence,ensure_ascii=False,sort_keys=True,indent=2)+"\n")
 write("prenominal-lexical-frames.tsv","".join("\t".join(r)+"\n" for r in sorted(pre_frames)))
 write("prenominal-lexical-evidence.json",json.dumps(pre_evidence,ensure_ascii=False,sort_keys=True,indent=2)+"\n")
 write("nominal-de-frames.tsv","".join("\t".join(r)+"\n" for r in sorted(de_frames)))
 write("nominal-de-evidence.json",json.dumps(de_evidence,ensure_ascii=False,sort_keys=True,indent=2)+"\n")
 write("nominal-subject-evidence.json",json.dumps(sorted(subject_evidence,key=lambda ev:ev["row"]),ensure_ascii=False,sort_keys=True,indent=2)+"\n")
 write("infinitival-clitics.tsv","single_controlled_object_clitic\t1\n")
 write("nominal-modifiers.tsv","possessive_de\t1\n")
 write("relational-nominals.tsv","typed_nominal_relation_de\t1\n")
 write("purpose-clauses.tsv","subject_controlled_purpose_infinitive\t1\n")
 write("nominal-coordination.tsv","explicit_binary_and\t1\n")
 write("predicate-coordination.tsv","typed_associative_adjective_predication\t1\n")
 write("discourse-clitics.tsv","adjacent_explicit_object_antecedent\t1\n")
 # Audit excluded imperative homographs, including lemmas not loaded
 # into the translation inventory. Only active finite surfaces are
 # retained, so this is not an extra dictionary or translation model.
 imp_rows={(r[0],r[7]) for r in formset if r[2].startswith("v") and r[6] not in ("infinitive","gerund","participle","passive_participle") and r[7] in imperatives[r[0]]}
 write("imperative-ambiguity.tsv","".join("\t".join(r)+"\n" for r in sorted(imp_rows)))
 morph_stats["active_imperative_homographs"]={l:sum(r[0]==l for r in imp_rows) for l in ("es","pt-BR")}
 # Require affirmative singular commands for both address forms in each
 # locale, with distinct third-person indicative in the actual pack.
 # An absent or incomplete imperative paradigm gives no permission.
 commands={"es":singular_imperatives(a.cache/"spa","es"),
           "pt-BR":singular_imperatives(a.cache/"portilex-verbs","pt-BR")}
 # Closed set of irregular second-person singular imperatives whose
 # cells are absent from the pinned sources (DRAE conjugation tables;
 # Infopedia conjugation for PT). Only person-2 cells whose surface
 # differs from the third-person present indicative are authored;
 # homophonous cases (PT ter -> tem) are deliberately not authored,
 # so those lemmas stay uncertified. Surfaces are recorded in the
 # per-lemma evidence contrasts serialized below.
 authored_imperatives={
  "es":{"decir":{"di"},"hacer":{"haz"},"ir":{"ve"},"poner":{"pon"},"salir":{"sal"},"ser":{"sé"},"tener":{"ten"},"venir":{"ven"},"ver":{"ve"},"saber":{"sé"}},
  "pt-BR":{"dizer":{"diz"},"fazer":{"faz"},"ir":{"vai"},"pôr":{"põe"},"ser":{"sê"},"vir":{"vem"}},
 }
 for lang,cells in authored_imperatives.items():
  for lemma,surfaces in cells.items():
   commands[lang][lemma]["2"]|=surfaces
 morph_stats["authored_imperative_cells"]={l:sum(len(v) for v in cells.values()) for l,cells in authored_imperatives.items()}
 present_third=collections.defaultdict(set)
 for l,ident,pos,person,number,_,tense,surface in formset:
  if pos in {"vi","vt","vc","vp"} and (person,number,tense)==("3","sg","present"):
   present_third[l,ident].add(surface)
 pro_drop_certified=[]
 for sl,src,tl,tgt,sp,tp,_ in kept:
  if sp not in {"vi","vt","vc","vp"} or tp not in {"vi","vt","vc","vp"}:continue
  ev=predicate_evidence.get((sl,src))
  if not ev or not ev.get("source_lemma") or not ev.get("target_lemma"):continue
  contrasts=[]
  for l,ident,lemma in ((sl,src,ev["source_lemma"]),(tl,tgt,ev["target_lemma"])):
   imperative=commands[l].get(lemma,{})
   present=present_third[l,ident]
   if len(present)!=1:break
   surface=next(iter(present))
   # Only the second-person imperative can be homophonous with the
    # third-person present indicative (tu/você-tu imperatives); usted
    # and voce imperatives use subjunctive forms, which are
    # morphologically distinct from the present indicative by
    # paradigm. Certification therefore requires an attested
    # second-person imperative distinct from the present surface.
   clean=bool(imperative.get("2")) and (l,surface) not in imp_rows and not any(surface in options for options in imperative.values())
   contrasts.append({"language":l,"lemma":lemma,"indicative":surface,"source_clean":clean,
                     "imperatives":{k:sorted(v) for k,v in sorted(imperative.items())}})
  if len(contrasts)==2 and contrasts[0]["source_clean"]:
   pro_drop_certified.append({"row":(sl,src,tl,tgt,contrasts[0]["indicative"],contrasts[1]["indicative"]),
                              "contrasts":contrasts})
 write("indicative-pro-drop.tsv","".join("\t".join(ev["row"])+"\n" for ev in sorted(pro_drop_certified,key=lambda ev:ev["row"])))
 write("indicative-pro-drop-evidence.json",json.dumps(pro_drop_certified,ensure_ascii=False,sort_keys=True,indent=2)+"\n")
 write("automatic-first-person.tsv","".join("\t".join(ev["row"])+"\n" for ev in first_person_records))
 write("automatic-first-person-evidence.json",json.dumps(first_person_records,ensure_ascii=False,sort_keys=True,indent=2)+"\n")
 morph_stats["imperative_contrast_pro_drop"]=dict(collections.Counter(ev["row"][0] for ev in pro_drop_certified))
 # Every mood-selecting matrix frame needs an independently supplied
 # directional entry, not an inference from the target spelling.
 sub_frames={"want_clause","prefer_clause","request_clause","doubt_clause"}
 governed=[]
 for sl,src,source_prep,target_prep in rows(HERE/"governed-prepositions.tsv",4):
  assert source_prep in {"de","in","with","about"} and target_prep in {"de","in","with","about"}
  if (sl,src) not in mapped:continue
  assert mapped[sl,src][4:6]==("vp","vp")
  governed.append((sl,src,source_prep,target_prep))
 assert len({r[:2] for r in governed})==len(governed)
 write("governed-prepositions.tsv","".join("\t".join(r)+"\n" for r in sorted(governed)))
 morph_stats["governed_preposition_frames"]=dict(collections.Counter(r[0] for r in governed))
 recipient_rows=[(sl,src,tgt) for sl,src,tl,tgt,sp,tp,_ in kept
                 if sp==tp=="vt" and src[3:] in {"send","show","deliver","offer"}]
 write("recipient-frames.tsv","".join("\t".join(r)+"\n" for r in sorted(recipient_rows)))
 negative_mood_rows=[(sl,src,tgt,"present_subjunctive") for sl,src,tl,tgt,sp,tp,_ in kept
                     if sp=="vcl" and src.split("_",1)[1] in {"think_clause","believe_clause"}]
 write("negative-complement-moods.tsv","".join("\t".join(r)+"\n" for r in sorted(negative_mood_rows)))
 mood_rows=[(sl,src,tgt,"subj_present") for sl,src,tl,tgt,sp,tp,_ in kept if sp=="vcl" and src.split("_",1)[1] in sub_frames]
 write("complement-moods.tsv","".join("\t".join(r)+"\n" for r in sorted(mood_rows)))
 if a.direct_lexicon:write("dbnary-direct-evidence.json",json.dumps({"records":direct_evidence,"sources":direct_document["sources"],"stats":direct_document["stats"]},ensure_ascii=False,sort_keys=True,indent=2)+"\n")
 write("curated-object-extension-evidence.json",json.dumps(curated_object_evidence,ensure_ascii=False,sort_keys=True,indent=2)+"\n")
 write("ud-valency-evidence.json",json.dumps(ud_evidence,ensure_ascii=False,sort_keys=True,indent=2)+"\n")
 write("proper-person-evidence.json",json.dumps(proper_people,ensure_ascii=False,sort_keys=True,indent=2)+"\n")
 write("geographical-location-evidence.json",json.dumps(territory_records,ensure_ascii=False,sort_keys=True,indent=2)+"\n")
 write("forms.tsv","".join("\t".join(r)+"\n" for r in sorted(formset)))
 write("form-provenance.tsv","".join("\t".join((*r,form_origins[r]))+"\n" for r in sorted(formset)))
 write("noun-classes.tsv","".join("\t".join(r)+"\n" for r in sorted(class_rows)))
 assert all((sl,src,semantic_class) in class_rows for sl,src,semantic_class,_ in scoped_context_rows)
 write("scoped-noun-senses.tsv","".join("\t".join(r)+"\n" for r in sorted(scoped_context_rows)))
 write("scoped-object-nouns.tsv","".join("\t".join(r)+"\n" for r in sorted(exact_object_rows)))
 write("contextual-domain-evidence.json",json.dumps(domain_records,ensure_ascii=False,sort_keys=True,indent=2)+"\n")
 write("generation-only-identities.tsv","".join("\t".join(r)+"\n" for r in sorted(generation_only)))
 write("analysis-only-forms.tsv","".join("\t".join((*e["row"],e["canonical"]))+"\n" for e in closure_alias_records))
 write("directional-feature-closure-evidence.json",json.dumps({"analysis_only":closure_alias_records,"canonical_cells":closure_records},ensure_ascii=False,sort_keys=True,indent=2)+"\n")
 write("scoped-object-evidence.json",json.dumps(sorted(exact_object_evidence,key=lambda ev:ev["row"]),ensure_ascii=False,sort_keys=True,indent=2)+"\n")
 write("lexical-alias-evidence.json",json.dumps(sorted(alias_records,key=lambda ev:(ev["source_language"],ev["source_id"])),ensure_ascii=False,sort_keys=True,indent=2)+"\n")
 write("animal-kind-evidence.json",json.dumps(sorted(animal_records,key=lambda ev:(ev["source_language"],ev["source_id"])),ensure_ascii=False,sort_keys=True,indent=2)+"\n")
 write("ud-nominal-cell-evidence.json",json.dumps({"cells":ud_cell_records,"mappings":ud_new_records},ensure_ascii=False,sort_keys=True,indent=2)+"\n")
 write("ud-finite-cell-evidence.json",json.dumps(ud_finite_records,ensure_ascii=False,sort_keys=True,indent=2)+"\n")
 write("scoped-adverbs.tsv","".join("\t".join(r)+"\n" for r in sorted(scoped_adv_rows)))
 write("scoped-adverb-evidence.json",json.dumps(sorted(scoped_adv_evidence,key=lambda ev:ev["row"]),ensure_ascii=False,sort_keys=True,indent=2)+"\n")
 write("cross-dictionary-evidence.json",json.dumps(cross_records,ensure_ascii=False,sort_keys=True,indent=2)+"\n")
 write("qualified-human-roles.tsv","".join("\t".join(r)+"\n" for r in sorted(human_role_rows)))
 write("qualified-human-role-evidence.json",json.dumps(human_role_records,ensure_ascii=False,sort_keys=True,indent=2)+"\n")
 write("exact-sense-argument-evidence.json",json.dumps(slot_records,ensure_ascii=False,sort_keys=True,indent=2)+"\n")
 write("directional-nominal-inventory-evidence.json",json.dumps(nominal_inventory_records,ensure_ascii=False,sort_keys=True,indent=2)+"\n")
 write("contextual-directional-inventory-evidence.json",json.dumps(contextual_inventory,ensure_ascii=False,sort_keys=True,indent=2)+"\n")
 write("nominal-inventory-morphology-evidence.json",json.dumps(inventory_morph_records,ensure_ascii=False,sort_keys=True,indent=2)+"\n")
 write("partial-pure-valency-evidence.json",json.dumps(partial_valency_records,ensure_ascii=False,sort_keys=True,indent=2)+"\n")
 write("directional-role-graph-evidence.json",json.dumps(sorted(role_graph,key=lambda r:(r["row"],r["role"])),ensure_ascii=False,sort_keys=True,indent=2)+"\n")
 write("nominal-expression-evidence.json",json.dumps(mwe_records,ensure_ascii=False,sort_keys=True,indent=2)+"\n")
 write("argument-classes.tsv","".join("\t".join(r)+"\n" for r in sorted(class_policy)))
 common_gender=[]
 for sl,src,tl,tgt,sp,tp,_ in kept:
  source_record=nominals.get(src[3:])
  if sp!="noun" or not source_record or source_record[2]!="mf":continue
  target_record=nominals.get(tgt[3:])
  assert tp=="noun" and target_record and target_record[5]=="mf"
  common_gender.append((sl,src))
 write("common-gender-nouns.tsv","".join("\t".join(r)+"\n" for r in sorted(common_gender)))
 morph_stats["common_gender_directional_nouns"]=dict(collections.Counter(row[0] for row in common_gender))
 (a.out/"princeton-wordnet-LICENSE.txt").write_bytes(wordnet_license)
 # acquire() already copies apertium-license.txt. Do not emit a
 # case-only duplicate: artifact archives are case-insensitive.
 for l,name in (("es","es-ptBR"),("pt-BR","ptBR-es")):
  write(name+".tsv","".join("\t".join(r)+"\n" for r in sorted(kept) if r[0]==l))
 # The authored constraints take precedence. Independently observed
 # ser/estar uses can activate predication for an otherwise attributive
 # directional adjective when both documented sense inventories agree.
 copular={(l,("es_" if l=="es" else "pt_")+k):r[-1]
          for l in ("es","pt-BR") for k,r in sorted(adjectives.items())
          if (l,("es_" if l=="es" else "pt_")+k,"adj") in available}
 copula_witnesses=collections.defaultdict(lambda:collections.defaultdict(set))
 for lang,key in (("es","ud-es-train"),("es","ud-es-ancora-train"),
                  ("pt-BR","ud-pt-train"),("pt-BR","ud-pt-porttinari-train")):
  with (a.cache/key).open(encoding="utf-8") as source:observations=ud_predicative_adjectives(source)
  for lemma,modes in observations.items():
   for mode in modes:copula_witnesses[lang,lemma][mode].add(key)
 copular_evidence=[]
 for record in evidence:
  sl,src=record["source_language"],record["source_id"]
  if (sl,src) in copular or (sl,src) not in mapped:continue
  _,_,tl,tgt,sp,tp,_=mapped[sl,src]
  if sp!="adj" or tp!="adj" or "source_lemma" not in record:continue
  lemma,target=record["source_lemma"],record["target_lemma"]
  senses=wn_data[sl].get((lemma,"a"),set())
  target_senses=wn_data[tl].get((target,"a"),set())
  # Preserve already accepted modes. For newly admitted inventory
  # identities, use their complete supplemental WordNet inventory,
  # rather than rechecking a different, narrower source inventory.
  mode_basis="original_wordnet"
  if not senses or not senses<=target_senses or set(record.get("shared_synsets",[]))!=senses:
   if "_inventory_" not in src:continue
   senses=supplemental_senses(sl,lemma,"a");target_senses=supplemental_senses(tl,target,"a")
   if not senses or not senses<=target_senses or set(record.get("shared_synsets",[]))!=senses:continue
   if set(record.get("source_documented_synsets",[]))!=senses or set(record.get("target_documented_synsets",[]))!=target_senses:continue
   mode_basis="complete_supplemental_directional_inventory"
  # The complete documented directional mapping is already admitted.
  # Copula compatibility is a separate positive bilingual usage
  # constraint; equality of unrelated additional target senses is
  # not necessary to realize the mapped source adjective.
  source_modes=copula_witnesses.get((sl,lemma),{})
  target_modes=copula_witnesses.get((tl,target),{})
  modes=source_modes.keys()&target_modes.keys()
  if not modes:continue
  copular[sl,src]="both" if len(modes)==2 else "identity" if "ser" in modes else "state"
  copular_evidence.append({"source_language":sl,"source_id":src,"target_id":tgt,
                           "source_lemma":lemma,"target_lemma":target,"shared_synsets":sorted(senses),
                           "target_documented_synsets":sorted(target_senses),"inventory_basis":mode_basis,
                           "evidence":{mode:{"source":sorted(source_modes[mode]),"target":sorted(target_modes[mode])}
                                       for mode in sorted(modes)},"quality":"UNREVIEWED"})
 write("copular.tsv","".join("\t".join((l,ident,mode))+"\n" for (l,ident),mode in sorted(copular.items())))
 write("copular-evidence.json",json.dumps(copular_evidence,ensure_ascii=False,sort_keys=True,indent=2)+"\n")
 morph_stats["attested_copular_adjectives"]=dict(collections.Counter(record["source_language"] for record in copular_evidence))
 write("provenance.json",json.dumps({"sources":audit,"curated_files":{p.name:digest(p.read_bytes()) for p in sorted(HERE.glob("*.tsv"))},"sense_evidence":evidence,"withheld":rejected,"forms_by_origin":dict(provenance),"forms_by_language":dict(collections.Counter(r[0] for r in formset)),"morphology_source_counts":morph_stats,"portuguese_finite_source_differences":pt_conflicts,"semantic_noun_classes":len(class_rows),"directional_class_frames":len(class_policy),"mappings_by_direction":dict(collections.Counter(r[0] for r in kept)),"quality":"UNREVIEWED","distribution":"Mixed-source experimental data; original Apertium GPL and UniMorph/OpenWN CC BY-SA 3.0 notices and MIT/CC BY PortiLexicon-UD notices retained. UD GSD annotation derivatives CC BY-SA 4.0; no raw sentence text redistributed. Production clearance and upstream UNITEX-PB provenance review not granted."},ensure_ascii=False,sort_keys=True,indent=2)+"\n")
 for s in audit:
  if "license" in s["id"] or "citation" in s["id"]:shutil.copyfile(a.cache/s["id"],a.out/(s["id"]+".txt"))
 write("ATTRIBUTION.txt","UniMorph Spanish: English Wiktionary contributors; UniMorph Portuguese: source described by upstream as Wikipedia. UniMorph data CC BY-SA 3.0.\nMCR 3.0 Spanish WordNet CC BY 3.0; OpenWN-PT CC BY-SA 3.0; Princeton WordNet 3.0 attribution/license obligations remain applicable to concept IDs. See copied upstream notices, citation files, provenance.json and https://wordnet.princeton.edu/license-and-commercial-use ; https://creativecommons.org/licenses/by-sa/3.0/ ; https://creativecommons.org/licenses/by/3.0/ .\nPortiLexicon-UD: Lopes, Duran, Fernandes and Pardo (LREC 2022), https://aclanthology.org/2022.lrec-1.715/ ; repository MIT notice and authors\x27 resource page https://sites.google.com/icmc.usp.br/poetisa/resources-and-tools (CC BY for data); based partly on UNITEX-PB, upstream production redistribution review remains outstanding. No upstream scripts or taggers executed.\nCompiled modifications: filtered morphology, Brazilian finite cells from pinned PortiLexicon-UD VERB/AUX with all UniMorph discrepancies audited, missing-cell supplement from pinned historical UniMorph Spanish, explicit regular tuteo policy, original regular finite -ir paradigm supplement for escribir, curated context/lexical mappings and BR feature policy. No upstream executable or probabilistic model imported. Not cleared for production distribution.\nUD Spanish-GSD and Portuguese-GSD: Universal Dependencies contributors, pinned revisions and citation READMEs in provenance.json; annotations CC BY-SA 4.0 (https://creativecommons.org/licenses/by-sa/4.0/). Extracted lemma-level positive grammatical relations, no underlying sentence texts or frequency weights. Upstream README identifies some automatically generated annotations; not independent linguistic gold. Combined research adaptation CC BY-SA 4.0; original notices retained.\n")
 with (a.out/"ATTRIBUTION.txt").open("a",encoding="utf-8") as attribution:
  attribution.write("UD Spanish-AnCora: Taulé, Martí and Recasens (LREC 2008), University of Barcelona; pinned CC BY 4.0 LICENSE and original README copied. UD Portuguese-Porttinari: Duran, Lopes, Nunes and Pardo (STIL 2023), Pardo et al. (STIL 2021), pinned CC BY 4.0 LICENSE and README copied. Only positive lemma-level annotation relations extracted from training folds; no news sentence text redistributed. See https://universaldependencies.org/treebanks/es_ancora/ and https://universaldependencies.org/treebanks/pt_porttinari/ . Production text-rights and resource clearance are not claimed.\n")
 with (a.out/"ATTRIBUTION.txt").open("a",encoding="utf-8") as attribution:
  attribution.write("OpenWordnet-PT revision 264016d5899e6969f6f7cb4f1d75fa06037c1fd7: CC BY 4.0; Princeton WordNet 3.0 notice applies. Literal WordSense labels, supplemental non-destructive sense inventory; original LICENSE and README retained. Production clearance pending.\n")
 with (a.out/"ATTRIBUTION.txt").open("a",encoding="utf-8") as attribution:
  attribution.write("PanLex (2019-10-01 snapshot), Kamholz, Pool and Colowick (LREC 2014), ACoLi TIAD conversion, https://panlex.org/ and https://github.com/acoli-repo/acoli-dicts ; CC0-1.0. Pinned source archive, URI witnesses, original license and citation retained. Only exact WordNet-sense corroboration; no raw corpus or translation runtime.\n")
 with (a.out/"ATTRIBUTION.txt").open("a",encoding="utf-8") as attribution:
  attribution.write("Apertium Spanish-Portuguese bilingual and monolingual dictionaries: pinned revision 0a678afe063cc7243d2fab0495867d719d497efb. Original GPL COPYING retained as apertium-license.txt. Literal lexical and morphological extraction only; independent modern corpus and sense checks required. No upstream runtime or probabilistic models executed. Mixed-source research data; production redistribution and license compatibility review pending.\n")
 if a.direct_lexicon:
  with (a.out/"ATTRIBUTION.txt").open("a",encoding="utf-8") as attribution:attribution.write("DBnary: Gilles Serasset, Wiktionary contributors, fixed 20250801 dataset, https://doi.org/10.5281/zenodo.17686806. Zenodo CC BY 4.0 metadata; upstream Wiktionary CC BY-SA attribution and share-alike retained. Only core direct lexical translations, no inferred enhancement data. Build-time RDF extraction; no runtime dependency.\n")
 assert len(kept)>=20 and sum(provenance.values())>500, (len(kept),provenance)
 files={p.name:digest(p.read_bytes()) for p in sorted(a.out.iterdir()) if p.is_file() and p.name not in {"manifest.tsv","SHA256SUMS"}}
 content_id=digest(json.dumps(files,sort_keys=True).encode())[:20]
 manifest={"format":"2","resource_id":"iberian-research-"+content_id,"scope":"research-linguistic-data","languages":"es,pt-BR","algorithm":"explicit-unweighted-forms-v2","provenance":"provenance.json","license":"Mixed-source experimental data; upstream GPL and CC terms in ATTRIBUTION.txt; redistribution review pending","forms_count":str(len(formset)),"es_mapping_count":str(sum(r[0]=="es" for r in kept)),"pt_mapping_count":str(sum(r[0]=="pt-BR" for r in kept))}
 write("manifest.tsv","".join(k+"\t"+v+"\n" for k,v in sorted(manifest.items())))
 files["manifest.tsv"]=digest((a.out/"manifest.tsv").read_bytes())
 write("SHA256SUMS","".join(v+"  "+k+"\n" for k,v in sorted(files.items())))
 print("COMPILED",json.dumps({"resource_id":manifest["resource_id"],"forms":len(formset),"forms_by_origin":dict(provenance),"mappings":dict(collections.Counter(r[0] for r in kept)),"withheld":len(rejected),"morphology":morph_stats},ensure_ascii=False,sort_keys=True))
if __name__=="__main__":main()
