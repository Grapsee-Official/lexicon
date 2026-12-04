"""Evaluate frozen held-out sources; prepare blinded, ungraded review packets."""
import argparse,csv,hashlib,json,random,tarfile,zipfile,re
from collections import Counter
from pathlib import Path
from apertium_candidate import OfflineCandidate,nfc
from rule_translation_v3 import translate as v3
from translation_metrics import exact_scores
def read_flores(path):
    texts={}
    with tarfile.open(path,"r:gz") as tar:
        for lang,tag in {"es":"spa_Latn","pt":"por_Latn"}.items():
            member=next(m for m in tar.getmembers() if m.isfile() and Path(m.name).name==tag+".devtest")
            texts[lang]=tar.extractfile(member).read().decode().splitlines()
    assert len(texts["es"])==len(texts["pt"])==1012
    return list(zip(texts["es"],texts["pt"]))
def read_short(path):
    with zipfile.ZipFile(path) as z:
        left,right=([line for line in z.read(next(n for n in z.namelist() if n.endswith("."+lang))).decode().splitlines()] for lang in ("es","pt"))
    assert len(left)==len(right)
    pairs=list(dict.fromkeys((l,r) for l,r in zip(left,right) if 1<=len(l.split())<=12 and 1<=len(r.split())<=12))
    random.Random(20261203).shuffle(pairs)
    assert len(pairs)>=1000
    return pairs[:1000]
def numeric(text):
    # A diagnostic only. Locale punctuation/word-form numbers need human review.
    return Counter(re.findall(r"\d+",text))
def evaluate(name,src,tgt,pairs,engine,review):
    candidates=engine.translate_batch(src,tgt,[s for s,_ in pairs])
    assert len(candidates)==len(pairs)
    summary=Counter(total=len(pairs))
    for i,((source,reference),out) in enumerate(zip(pairs,candidates),1):
        old=v3(src,tgt,source)
        summary["v3_outputs"]+=old["status"]!="unsupported"
        literal,boundary=exact_scores(old.get("output",""),reference)
        summary["v3_exact"]+=literal;summary["v3_boundary_exact"]+=boundary
        summary["candidate_outputs"]+=out.status=="candidate"
        literal,boundary=exact_scores(out.output,reference)
        summary["candidate_exact"]+=literal;summary["candidate_boundary_exact"]+=boundary
        if out.output:
            summary["candidate_unchanged_source"]+=nfc(out.output).casefold()==nfc(source).casefold()
            summary["candidate_digit_token_changed"]+=numeric(out.output)!=numeric(source)
        for label,output,status,reason in [
            ("lexora-v3",old.get("output",""),old["status"],old.get("reason","")),
            ("offline-apertium",out.output,out.status,out.reason),
        ]:
            review.append({"dataset":name,"source_language":src,"target_language":tgt,"row":i,"source":source,"reference":reference,"engine":label,"output":output,"status":status,"reason":reason})
    summary["candidate_abstentions"]=summary["total"]-summary["candidate_outputs"]
    return dict(summary)
def main():
    p=argparse.ArgumentParser()
    p.add_argument("--flores",type=Path,required=True);p.add_argument("--short",type=Path,required=True)
    p.add_argument("--out",type=Path,required=True)
    a=p.parse_args();a.out.mkdir(parents=True,exist_ok=True)
    engine=OfflineCandidate();review=[];summary={}
    for name,pairs in (("flores",read_flores(a.flores)),("short-tatoeba",read_short(a.short))):
        summary[name]={}
        for src,tgt,data in (("es","pt",pairs),("pt","es",[(r,l) for l,r in pairs])):
            summary[name][src+"-"+tgt]=evaluate(name,src,tgt,data,engine,review)
    fields=["dataset","source_language","target_language","row","source","reference","engine","output","status","reason"]
    with (a.out/"all-results.csv").open("w",encoding="utf-8-sig",newline="") as f:
        w=csv.DictWriter(f,fieldnames=fields);w.writeheader();w.writerows(review)
    # Deterministically sample up to 50 emitted and 50 abstained rows per
    # dataset/direction/engine, but omit engine names and status in review copy.
    # Abstentions are intentional no-output cases, not fabricated translations.
    groups={}
    for r in review:
        key=(r["dataset"],r["source_language"],r["target_language"],r["engine"],bool(r["output"]))
        groups.setdefault(key,[]).append(r)
    rng=random.Random(20261204);sample=[]
    for key,rows in sorted(groups.items()):
        sample+=rng.sample(rows,min(len(rows),50))
    rng.shuffle(sample)
    blinded=[];key=[]
    for i,r in enumerate(sample,1):
        rid=f"IB-{i:04d}"
        blinded.append({"review_id":rid,"source_language":r["source_language"],"target_language":r["target_language"],"source":r["source"],"reference":r["reference"],"candidate":r["output"],"adequacy_1_to_5":"","grammar_1_to_5":"","naturalness_1_to_5":"","meaning_added_or_omitted":"","notes":""})
        key.append({"review_id":rid,**r})
    for name in ("reviewer-A.csv","reviewer-B.csv"):
        with (a.out/name).open("w",encoding="utf-8-sig",newline="") as f:
            w=csv.DictWriter(f,fieldnames=list(blinded[0]));w.writeheader();w.writerows(blinded)
    (a.out/"coordinator-key.json").write_text(json.dumps(key,ensure_ascii=False,indent=2))
    report={"results":summary,"review_rows":len(blinded),"human_quality":"NOT RUN","flores_sha256":hashlib.sha256(a.flores.read_bytes()).hexdigest(),"short_sha256":hashlib.sha256(a.short.read_bytes()).hexdigest(),"note":"No-marker output is a candidate, not an accepted translation. Literal exact and NFC plus boundary-trim exact are distinct; neither measures semantic adequacy. This locally installed external engine remains experimental. No production dependency or redistribution."}
    (a.out/"report.json").write_text(json.dumps(report,ensure_ascii=False,indent=2)+"\n")
    print(json.dumps(report,ensure_ascii=False))
if __name__=="__main__":main()
