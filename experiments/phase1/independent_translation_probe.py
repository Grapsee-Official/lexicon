#!/usr/bin/env python3
"""Independent reference coverage evaluation, not human grading of output.
Reads the public FLORES-200 devtest parallel corpus; never trains/changes rules.
"""
import argparse, csv, hashlib, json, tarfile
from collections import Counter
from pathlib import Path
from rule_translation import PAIRS, translate, nfc
CODES={"en":"eng_Latn","bn":"ben_Beng","es":"spa_Latn","pt":"por_Latn"}
SOURCE="https://dl.fbaipublicfiles.com/nllb/flores200_dataset.tar.gz"
def main():
    p=argparse.ArgumentParser()
    p.add_argument("--archive",type=Path,required=True);p.add_argument("--out",type=Path,required=True)
    a=p.parse_args(); a.out.mkdir(parents=True,exist_ok=True)
    digest=hashlib.sha256(a.archive.read_bytes()).hexdigest()
    texts={}
    with tarfile.open(a.archive,"r:gz") as tar:
        for code,tag in CODES.items():
            members=[m for m in tar.getmembers() if m.isfile() and Path(m.name).name==tag+".devtest"]
            if len(members)!=1: raise RuntimeError(f"Expected exactly one {tag} devtest file")
            texts[code]=tar.extractfile(members[0]).read().decode("utf-8").splitlines()
    assert len({len(x) for x in texts.values()})==1 and len(texts["en"])==1012
    results={}
    with (a.out/"independent_review.csv").open("w",encoding="utf-8-sig",newline="") as f:
        writer=csv.writer(f);writer.writerow(["source","target","row","input","reference","output","status","reason","reviewer","adequacy_1_to_5","grammar_1_to_5","naturalness_1_to_5","notes"])
        for source,target in sorted(PAIRS):
            counts=Counter(); exact=0
            for i,(sentence,reference) in enumerate(zip(texts[source],texts[target]),1):
                result=translate(source,target,sentence)
                counts[result["status"]]+=1
                output=result.get("output","")
                exact+=bool(output) and nfc(output)==nfc(reference)
                writer.writerow([source,target,i,sentence,reference,output,result["status"],result.get("reason",""),"","","","",""])
            emitted=counts["structural"]+counts["phrase_rule"]
            results[f"{source}-{target}"]={"sentences":1012,"emitted":emitted,"abstentions":counts["unsupported"],"coverage":emitted/1012,"exact_reference_matches":exact,"conditional_exact_match":exact/emitted if emitted else None,"statuses":dict(counts)}
    report={"source":SOURCE,"source_archive_sha256":digest,"dataset":"FLORES-200 devtest","license":"CC BY-SA 4.0; retain original corpus attribution","results":results,"human_review_of_prototype_output":"UNKNOWN","note":"Independent human reference corpus measures coverage and exact matches; neither proves adequacy or naturalness. No model or API was used."}
    (a.out/"independent_report.json").write_text(json.dumps(report,indent=2,ensure_ascii=False)+"\n",encoding="utf-8")
    print(json.dumps(report,ensure_ascii=False))
if __name__=="__main__": main()
