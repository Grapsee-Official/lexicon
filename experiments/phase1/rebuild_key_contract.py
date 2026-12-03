"""Rebuild the exact frozen record sample and compare semantic contents."""
import argparse,hashlib,json,sqlite3,sys
from collections import defaultdict
from pathlib import Path
sys.path.insert(0,str(Path(__file__).resolve().parents[2]/"native/etl/scripts"))
from etl_pipeline import run_pipeline,catalog_accent_key
from stage_native_packs import build_catalog
from package_native_catalog import validate_catalog
p=argparse.ArgumentParser()
p.add_argument("--sample-root",type=Path,required=True)
p.add_argument("--baseline",type=Path,required=True)
p.add_argument("--out",type=Path,required=True)
a=p.parse_args();a.out.mkdir(parents=True,exist_ok=True)
sample=a.sample_root/"sample.jsonl"
sampling=json.loads((a.sample_root/"sampling.json").read_text())
metadata=json.loads((a.sample_root/"upstream.json").read_text())
assert hashlib.sha256(sample.read_bytes()).hexdigest()==sampling["sample_sha256"]
assert sum(sampling["sampled_records"].values())==24000
base_info=json.loads((a.baseline/"catalog.json").read_text())
assert hashlib.sha256((a.baseline/"lexicon.sqlite").read_bytes()).hexdigest()==base_info["sha256"]
manifest=run_pipeline(str(sample),str(a.out/"packs"),minimum_words=1000,source_url=metadata["url"],source_date=metadata["snapshot_date"])
new=build_catalog(a.out/"packs",a.out/"catalog",allow_partial=True)
validate_catalog(a.out/"catalog",allow_development=True)
try:validate_catalog(a.out/"catalog")
except ValueError:pass
else:raise AssertionError("Partial catalogue eligible for production")
def connect(path):return sqlite3.connect(path.resolve().as_uri()+"?mode=ro",uri=True)
before=connect(a.baseline/"lexicon.sqlite");after=connect(a.out/"catalog"/"lexicon.sqlite")
assert new["word_count"]==base_info["word_count"]==12866
assert new["translation_count"]==base_info["translation_count"]==5271
queries=[
("entries","SELECT id,word,phonetic,part_of_speech,definitions,etymology,synonyms,antonyms,examples,language,word_nfc FROM words ORDER BY id"),
("folded","SELECT id,folded FROM word_lookup ORDER BY id"),
("translations","SELECT * FROM translations ORDER BY word_id,target_language,source_language,translated,transliteration,sense"),
("sources","SELECT * FROM word_sources ORDER BY word_id,source_language,page_title"),
("languages","SELECT * FROM catalog_word_languages ORDER BY id"),
]
for name,sql in queries:
 assert before.execute(sql).fetchall()==after.execute(sql).fetchall(),name+" changed"
def stats(c):
 groups=defaultdict(set);totals=defaultdict(lambda:{"entries":0,"changed_key":0,"collision_groups":0})
 keys={}
 for id,lang,word,key,fold in c.execute("SELECT w.id,l.code,w.word,w.word_no_diacritics,k.folded FROM words w JOIN catalog_word_languages l ON l.id=w.id JOIN word_lookup k ON k.id=w.id"):
  totals[lang]["entries"]+=1;totals[lang]["changed_key"]+=word!=key
  groups[lang,key].add(fold);keys[id]=key
 for (lang,key),folds in groups.items():
  if len(folds)>1:totals[lang]["collision_groups"]+=1
 return totals,keys
b,bk=stats(before);n,nk=stats(after)
for word,key,lang in after.execute("SELECT w.word,w.word_no_diacritics,l.code FROM words w JOIN catalog_word_languages l ON l.id=w.id"):
 assert key==catalog_accent_key(word,lang),word
assert n["zh"]["collision_groups"]==0
report={"baseline_sha256":base_info["sha256"],"rebuilt_sha256":new["sha256"],"source_sample_sha256":sampling["sample_sha256"],"identities_preserved":12866,"translations_preserved":5271,"changed_accent_keys":sum(bk[k]!=nk[k] for k in bk),"before":b,"after":n,"translation_only_retained":after.execute("SELECT count(*) FROM words WHERE definitions='[]' AND EXISTS(SELECT 1 FROM translations t WHERE t.word_id=words.id)").fetchone()[0],"note":"Latin accent fallback may still collide; not an identity key. Existing frozen source has one translation-only record; no fabricated gloss."}
(a.out/"key_contract_report.json").write_text(json.dumps(report,ensure_ascii=False,indent=2)+"\n")
print(json.dumps(report,ensure_ascii=False))
