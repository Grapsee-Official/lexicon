"""Construct disposable negative fixtures; never mutate source catalogue."""
import argparse,shutil,sqlite3
from pathlib import Path
p=argparse.ArgumentParser();p.add_argument("--catalog",type=Path,required=True);p.add_argument("--out",type=Path,required=True);a=p.parse_args()
a.out.mkdir(parents=True,exist_ok=True)
for name,sql in [
 ("wrong-version","UPDATE catalog_metadata SET value='99' WHERE key='catalog_version'"),
 ("missing-schema","DROP TABLE word_sources"),
 ("bad-count","UPDATE catalog_metadata SET value='0' WHERE key='word_count'"),
 ("non-numeric-count","UPDATE catalog_metadata SET value='garbage' WHERE key='translation_count'"),
 ("inconsistent-count","UPDATE catalog_metadata SET value='1' WHERE key='word_count'"),
]:
 d=a.out/name;d.mkdir(exist_ok=True)
 target=d/"lexicon.sqlite";shutil.copyfile(a.catalog/"lexicon.sqlite",target)
 with sqlite3.connect(target) as c:c.execute(sql)
for name,data in [("empty",b""),("not-sqlite",b"not a SQLite catalogue"),("truncated",(a.catalog/"lexicon.sqlite").read_bytes()[:256])]:
 d=a.out/name;d.mkdir(exist_ok=True);(d/"lexicon.sqlite").write_bytes(data)
