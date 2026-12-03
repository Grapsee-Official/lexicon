"""Structural quality audit; human semantic adjudication remains pending."""
import argparse,csv,hashlib,json,random,sqlite3,unicodedata as u
from collections import Counter,defaultdict
from pathlib import Path
from urllib.parse import urlsplit,unquote
p=argparse.ArgumentParser();p.add_argument("--catalog",type=Path,required=True);p.add_argument("--out",type=Path,required=True);a=p.parse_args()
a.out.mkdir(parents=True,exist_ok=True)
db=a.catalog/"lexicon.sqlite"
manifest=json.loads((a.catalog/"catalog.json").read_text())
assert hashlib.sha256(db.read_bytes()).hexdigest()==manifest["sha256"]
c=sqlite3.connect(db.resolve().as_uri()+"?mode=ro",uri=True)
assert c.execute("PRAGMA integrity_check").fetchone()==("ok",)
assert not c.execute("PRAGMA foreign_key_check").fetchall()
stats=defaultdict(Counter);review=defaultdict(list);errors=[];collision=defaultdict(set)
for row in c.execute("""SELECT w.id,l.code,w.word,w.word_nfc,k.folded,w.word_no_diacritics,w.part_of_speech,w.phonetic,w.definitions,w.etymology,w.synonyms,w.antonyms,w.examples FROM words w JOIN catalog_word_languages l ON l.id=w.id JOIN word_lookup k ON k.id=w.id ORDER BY l.code,w.id"""):
 id,lang,word,nfc,fold,stripped,pos,phon,defs,etym,syn,ant,ex=row
 s=stats[lang];s["entries"]+=1
 def flag(reason):errors.append({"id":id,"lang":lang,"reason":reason})
 if nfc!=u.normalize("NFC",word):flag("NFC_mismatch")
 if fold!=u.normalize("NFC",word.casefold()):flag("fold_mismatch")
 if not word or "\0" in word:flag("empty_or_NUL_headword")
 if stripped!=u.normalize("NFD",word):s["diacritic_key_changed"]+=1
 collision[(lang,stripped)].add(fold)
 arrays={}
 for label,value in (("definitions",defs),("synonyms",syn),("antonyms",ant),("examples",ex)):
  try:
   v=json.loads(value or "[]")
   if not isinstance(v,list) or any(not isinstance(x,str) or not x.strip() or "\0" in x for x in v):raise ValueError()
  except (TypeError,ValueError):flag("invalid_"+label);v=[]
  arrays[label]=v;s[label+"_values"]+=len(v)
  if not v:s["missing_"+label]+=1
  if len(set(v))!=len(v):s["duplicate_"+label]+=1
 for label,val in (("phonetic",phon),("etymology",etym),("part_of_speech",pos)):
  if not val:s["missing_"+label]+=1
 if pos in ("romanization","character","name"):s["pos_"+pos]+=1
 source=c.execute("SELECT page_title,page_url FROM word_sources WHERE word_id=? ORDER BY page_title",(id,)).fetchall()
 if not source:flag("missing_source")
 for title,url in source:
  parsed=urlsplit(url)
  if parsed.scheme!="https" or parsed.hostname!="en.wiktionary.org" or unquote(parsed.path)!=("/wiki/"+title.replace(" ","_")):flag("invalid_source_link")
 translations=c.execute("SELECT target_language,source_language,translated,transliteration,sense FROM translations WHERE word_id=? ORDER BY target_language,translated",(id,)).fetchall()
 s["translation_rows"]+=len(translations)
 if not translations:s["missing_translations"]+=1
 if translations and any(not t[4] for t in translations):s["entries_with_unlabelled_translation"]+=1
 review[lang].append([id,lang,word,pos,json.dumps(arrays["definitions"],ensure_ascii=False),phon,etym,json.dumps(source,ensure_ascii=False),json.dumps(translations,ensure_ascii=False),"","","","",""])
for (lang,key),values in collision.items():
 if len(values)>1:stats[lang]["accent_key_collision_groups"]+=1
assert sum(s["entries"] for s in stats.values())==manifest["word_count"]
with (a.out/"review_sample.csv").open("w",encoding="utf-8-sig",newline="") as f:
 w=csv.writer(f);w.writerow(["id","language","word","pos","definitions","phonetic","etymology","sources","translations","reviewer","sense_accuracy","script_accuracy","source_accuracy","notes"])
 for lang,rows in sorted(review.items()):
  rng=random.Random("phase1-corpus-review:"+lang)
  w.writerows(rng.sample(rows,min(100,len(rows))))
report={"catalog_sha256":manifest["sha256"],"unicode_python":u.unidata_version,"structural_errors":errors,"languages":stats,"review_sample_per_language":100,"human_review":"NOT RUN","note":"Missing metadata and accent collisions are reported, not treated as verified linguistic defects; source URLs checked structurally, not fetched."}
(a.out/"report.json").write_text(json.dumps(report,ensure_ascii=False,indent=2)+"\n")
print(json.dumps(report,ensure_ascii=False))
raise SystemExit(bool(errors))
