#!/usr/bin/env python3
"""Generate identical tests for the actual CI catalog, not synthetic dictionaries."""
import argparse,hashlib,json,shutil,sqlite3,unicodedata
from pathlib import Path
def main():
    p=argparse.ArgumentParser()
    p.add_argument("--catalog",type=Path,required=True);p.add_argument("--out",type=Path,required=True)
    a=p.parse_args();a.out.mkdir(parents=True,exist_ok=True)
    dbpath=a.catalog/"lexicon.sqlite";info=json.loads((a.catalog/"catalog.json").read_text())
    assert hashlib.sha256(dbpath.read_bytes()).hexdigest()==info["sha256"]
    shutil.copyfile(dbpath,a.out/"lexicon.sqlite")
    conn=sqlite3.connect(dbpath.resolve().as_uri()+"?mode=ro",uri=True)
    queries=[]
    for code in ("ar","bn","en","th","zh"):
        rows=conn.execute("""SELECT w.id,w.word,w.definitions FROM words w
        JOIN catalog_word_languages l ON l.id=w.id JOIN word_lookup k ON k.id=w.id
        WHERE l.code=? AND (SELECT count(*) FROM word_lookup x WHERE x.folded=k.folded)=1
        ORDER BY w.id""",(code,)).fetchall()
        rows=[(id,w,json.loads(defs)) for id,w,defs in rows if w and len(w)<50 and json.loads(defs) and "\x00" not in w]
        assert len(rows)>=20,code
        selected=rows[:20]
        # Prefer actual non-BMP headwords and definitions to verify the JNI conversion.
        supplementary=next((r for r in rows if any(ord(c)>0xFFFF for c in r[1])),None)
        if supplementary and supplementary not in selected:selected.append(supplementary)
        supplementary_definition=next((r for r in rows if any(ord(c)>0xFFFF for d in r[2] for c in d)),None)
        if supplementary_definition and supplementary_definition not in selected:selected.append(supplementary_definition)
        for id,w,definitions in selected:
            queries.append({"id":id,"word":w,"nfd":unicodedata.normalize("NFD",w),"definitions":definitions,"language":code,
                            "prefix":unicodedata.normalize("NFC",w.casefold())[:1]})
    conn.close()
    (a.out/"cases.json").write_text(json.dumps(queries,ensure_ascii=False,indent=2),encoding="utf-8")
    print("real catalogue test cases",len(queries),"supplementary_headwords",sum(any(ord(c)>0xffff for c in r["word"]) for r in queries))
if __name__=="__main__":main()
