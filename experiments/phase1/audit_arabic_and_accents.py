"""Exact frozen-source audit, not human review or corpus completeness claim."""
import argparse,csv,hashlib,json,random,sqlite3,sys,unicodedata as u
from collections import Counter,defaultdict
from pathlib import Path
sys.path.insert(0,str(Path(__file__).resolve().parents[2]/"native/etl/scripts"))
from wiktextract_records import iter_entries,clean_entry,normalize_nfc,word_id,pack_code
p=argparse.ArgumentParser();p.add_argument("--source",type=Path,required=True);p.add_argument("--catalog",type=Path,required=True);p.add_argument("--out",type=Path,required=True);a=p.parse_args()
a.out.mkdir(parents=True,exist_ok=True)
sample=a.source/"sample.jsonl";sampling=json.loads((a.source/"sampling.json").read_text())
assert hashlib.sha256(sample.read_bytes()).hexdigest()==sampling["sample_sha256"]
manifest=json.loads((a.catalog/"catalog.json").read_text())
db=a.catalog/"lexicon.sqlite"
assert hashlib.sha256(db.read_bytes()).hexdigest()==manifest["sha256"]
c=sqlite3.connect(db.resolve().as_uri()+"?mode=ro",uri=True)
assert c.execute("PRAGMA integrity_check").fetchone()==("ok",)
assert not c.execute("PRAGMA foreign_key_check").fetchall()
records=[json.loads(line) for line in sample.read_text().splitlines()]
raw=[r for r in records if pack_code(r.get("lang_code"))=="ar"]
assert len(raw)==12000
def shape(word):
 letters=[x for x in word if u.category(x).startswith("L")]
 arabic=sum("ARABIC" in u.name(x,"") for x in letters)
 return "arabic_letters_only" if letters and arabic==len(letters) else "mixed_arabic_other" if arabic else "no_arabic_letters"
def sense_class(r):
 senses=r.get("senses") or []
 glosses=[g for s in senses for g in (s.get("glosses") or s.get("raw_glosses") or []) if isinstance(g,str) and g.strip()]
 tags={t for s in senses for t in s.get("tags",[]) if isinstance(t,str)}
 if not glosses:return "no_gloss_with_form_of" if any(s.get("form_of") for s in senses) else "no_gloss"
 if any(s.get("form_of") for s in senses) or "form-of" in tags:return "gloss_with_form_of"
 return "gloss_other"
by_id=defaultdict(list)
for r in raw:by_id[word_id(normalize_nfc(r.get("word")),"ar",normalize_nfc(r.get("pos")))].append(r)
# Preserve exact per-record relationship by iterating the same parser order.
arabic_path=a.out/"arabic-source.jsonl"
arabic_path.write_text("".join(json.dumps(r,ensure_ascii=False)+"\n" for r in raw),encoding="utf-8")
source_stats=Counter();status_counts=Counter();strata=defaultdict(Counter);review=defaultdict(list);valid_ids=set()
entries=list(iter_entries(str(arabic_path)))
assert len(entries)==len(raw)
for i,(r,e) in enumerate(zip(raw,entries)):
 original_id=e.id
 assert original_id==word_id(normalize_nfc(r.get("word")),"ar",normalize_nfc(r.get("pos")))
 cls=sense_class(r);source_stats[cls]+=1
 try:
  e=clean_entry(e);status="retained";valid_ids.add(e.id)
 except ValueError as exc:status="rejected:"+str(exc)
 status_counts[status]+=1;strata[status][cls]+=1;strata[status]["pos:"+e.part_of_speech]+=1;strata[status]["script:"+shape(e.word)]+=1
 review[status].append([i+1,original_id,e.word,e.part_of_speech,cls,status,json.dumps(r.get("senses",[]),ensure_ascii=False),r.get("original_title") or r.get("word"),"","",""])
actual={r[0] for r in c.execute("SELECT id FROM catalog_word_languages WHERE code='ar'")}
assert valid_ids==actual
with (a.out/"arabic-review.csv").open("w",encoding="utf-8-sig",newline="") as f:
 w=csv.writer(f);w.writerow(["source_row","id","word","pos","source_class","etl_status","raw_senses","source_page","reviewer","disposition_correct","notes"])
 for status,rows in sorted(review.items()):
  w.writerows(random.Random("phase1:"+status).sample(rows,min(100,len(rows))))
arabic_path.unlink()
groups=defaultdict(list);global_groups=defaultdict(list);quality=defaultdict(Counter)
for id,lang,word,pos,fold,accent,defs,phon,etym,examples,syn,ant in c.execute("""SELECT w.id,l.code,w.word,w.part_of_speech,k.folded,w.word_no_diacritics,w.definitions,w.phonetic,w.etymology,w.examples,w.synonyms,w.antonyms FROM words w JOIN catalog_word_languages l ON l.id=w.id JOIN word_lookup k ON k.id=w.id ORDER BY l.code,w.id"""):
 row={"id":id,"language":lang,"word":word,"pos":pos,"folded":fold,"accent_key":accent}
 groups[lang,accent].append(row);global_groups[accent].append(row)
 q=quality[lang];q["entries"]+=1;q["pos:"+pos]+=1
 for name,val in (("definitions",defs),("examples",examples),("synonyms",syn),("antonyms",ant)):
  arr=json.loads(val or "[]");q[name+"_count"]+=len(arr);q["missing_"+name]+=not arr
 q["missing_phonetic"]+=not phon;q["missing_etymology"]+=not etym
 if lang=="ar":q["script:"+shape(word)]+=1
 q["missing_translations"]+=not c.execute("SELECT 1 FROM translations WHERE word_id=? LIMIT 1",(id,)).fetchone()
collisions=[]
for (lang,key),rows in sorted(groups.items()):
 if len({r["folded"] for r in rows})>1:collisions.append({"language":lang,"key":key,"members":rows})
cross=[{"key":key,"members":rows} for key,rows in sorted(global_groups.items()) if len({r["language"] for r in rows})>1 and len({r["folded"] for r in rows})>1]
with (a.out/"accent-collision-cases.tsv").open("w",encoding="utf-8",newline="") as f:
 w=csv.writer(f,delimiter="\t")
 # C++ uses frozen real IDs and original words from the DB itself.
 for group in collisions:
  for row in group["members"]:w.writerow([row["id"],row["language"]])
report={"source_sample_sha256":sampling["sample_sha256"],"catalog_sha256":manifest["sha256"],
 "arabic":{"raw_records":len(raw),"source_classes":source_stats,"record_status":status_counts,"status_strata":strata,"valid_unique_ids":len(valid_ids)},
 "quality":quality,"same_language_accent_collisions":collisions,"cross_language_distinct_fold_groups":len(cross),
 "human_review":"NOT RUN","note":"Raw-source tags/glosses and script shape are diagnostics; form-of entries without glosses are not invented definitions. Accent keys are not identity keys. No source semantic verification."}
(a.out/"report.json").write_text(json.dumps(report,ensure_ascii=False,indent=2)+"\n")
(a.out/"cross-language-collisions.json").write_text(json.dumps(cross,ensure_ascii=False,indent=2)+"\n")
print(json.dumps(report,ensure_ascii=False))
