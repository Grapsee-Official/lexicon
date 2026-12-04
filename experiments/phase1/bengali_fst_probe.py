"""External FST morphology experiment only. No learned tagger or translation.

Probe pinned Apertium incubator data against the independent frozen corpora.
Do not run its .prob tagger or treat morphology as a sentence translation.
"""
import argparse,collections,json,re,subprocess,tarfile,zipfile,random,hashlib
from pathlib import Path
p=argparse.ArgumentParser();p.add_argument("--fst",type=Path,required=True);p.add_argument("--flores",type=Path,required=True);p.add_argument("--short",type=Path,required=True);p.add_argument("--out",type=Path,required=True);a=p.parse_args()
a.out.mkdir(parents=True,exist_ok=True)
with tarfile.open(a.flores,"r:gz") as tar:
 texts={lang:tar.extractfile(next(m for m in tar.getmembers() if m.isfile() and Path(m.name).name==tag+".devtest")).read().decode().splitlines() for lang,tag in (("bn","ben_Beng"),("en","eng_Latn"))}
assert len(texts["bn"])==len(texts["en"])==1012
with zipfile.ZipFile(a.short) as z:
 left,right=([line for line in z.read(next(n for n in z.namelist() if n.endswith("."+lang))).decode().splitlines()] for lang in ("bn","en"))
assert len(left)==len(right)
pairs=list(dict.fromkeys((l,r) for l,r in zip(left,right) if 1<=len(l.split())<=12 and 1<=len(r.split())<=12))
random.Random(20261203).shuffle(pairs);pairs=pairs[:1000];assert len(pairs)==1000
# Apertium lexical units have escaped separators. Count only surface tokens
# containing letters; punctuation/number units are not lexical coverage.
unit=re.compile(r"\^((?:\\.|[^\\$])*)\$")
def split_fields(s):
 return re.split(r"(?<!\\)/",s)
def measure(lang,sentences):
 text="\n".join(sentences)+"\n"
 # lt-proc consumes an Apertium stream, not arbitrary unescaped source
 # text. Deformat plain text first to protect reserved stream characters.
 encoded=subprocess.run(["apertium-destxt"],input=text,text=True,capture_output=True,check=True,timeout=60)
 r=subprocess.run(["lt-proc",str(a.fst/(lang+".automorf.bin"))],input=encoded.stdout,text=True,capture_output=True,timeout=120)
 if r.returncode:
  raise RuntimeError(f"lt-proc {lang}: {r.stderr.strip()} (exit {r.returncode})")
 counts=collections.Counter();unknown=collections.Counter()
 for m in unit.finditer(r.stdout):
  fields=split_fields(m.group(1))
  if len(fields)<2 or not any(ch.isalpha() for ch in fields[0]):continue
  counts["lexical_units"]+=1
  analyses=fields[1:]
  if any(x.startswith("*") for x in analyses):
   counts["unknown"]+=1;unknown[fields[0]]+=1
  else:
   counts["recognized"]+=1
   if len(analyses)>1:counts["ambiguous"]+=1
   else:counts["single_analysis"]+=1
 assert counts["lexical_units"]>1000
 return {**counts,"recognized_fraction":counts["recognized"]/counts["lexical_units"],"ambiguous_among_recognized":counts["ambiguous"]/max(1,counts["recognized"]),"unknown_examples":unknown.most_common(40)}
report={"upstream_commit":"f61cc8e19daf538a74736880308a7957604878dc","flores_sha256":hashlib.sha256(a.flores.read_bytes()).hexdigest(),"short_sha256":hashlib.sha256(a.short.read_bytes()).hexdigest(),"flores":{l:measure(l,t) for l,t in texts.items()},"short":{l:measure(l,[p[i] for p in pairs]) for i,l in enumerate(("bn","en"))},"note":"Morphology coverage only, not translation output. Upstream full modes include probabilistic taggers; these were deliberately not run. No production dependency or redistribution."}
(a.out/"report.json").write_text(json.dumps(report,ensure_ascii=False,indent=2)+"\n")
print(json.dumps(report,ensure_ascii=False))
