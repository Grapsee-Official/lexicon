import argparse,csv,hashlib,json,random,subprocess,tarfile,zipfile,urllib.request
from collections import Counter
from pathlib import Path
from rule_translation import translate as v1, PAIRS, nfc
from rule_translation_v2 import translate as v2
from rule_translation_v3 import translate as v3
from rule_translation_v4 import translate as v4
from translation_metrics import exact_scores

def evaluate(source,target,pairs,out,apertium=None,dataset='flores'):
    stats={}
    for label,fn in (("v1",v1),("v2",v2),("v3",v3),("v4",v4)):
        count=Counter();exact=0;trimmed=0
        for i,(src,ref) in enumerate(pairs):
            result=fn(source,target,src); status=result["status"];count[status]+=1
            output=result.get("output","");literal,boundary=exact_scores(output,ref);exact+=literal;trimmed+=boundary
            out.writerow([dataset,label,source,target,i+1,src,ref,output,status,result.get("reason",""),"","",""])
        emitted=count["structural"]+count["phrase_rule"]
        stats[label]={"total":len(pairs),"emitted":emitted,"coverage":emitted/len(pairs),"exact_reference_matches":exact,"boundary_normalized_exact":trimmed,"conditional_exact":exact/emitted if emitted else None,"conditional_boundary_exact":trimmed/emitted if emitted else None,"statuses":dict(count)}
    if apertium:
        inputs="\n".join(s for s,_ in pairs)+"\n"
        result=subprocess.run(["apertium",apertium],input=inputs,text=True,capture_output=True,check=True,timeout=180)
        lines=result.stdout.splitlines()
        if len(lines)!=len(pairs):raise RuntimeError("Apertium output alignment failed")
        marked=0;exact=0;trimmed=0
        for i,((src,ref),output) in enumerate(zip(pairs,lines)):
            unknown=any(mark in output for mark in ("*","#","@"))
            marked+=unknown;literal,boundary=exact_scores(output,ref);exact+=literal;trimmed+=boundary
            out.writerow([dataset,"apertium-reference",source,target,i+1,src,ref,output,"unknown-marker" if unknown else "output","","","",""])
        stats["apertium-reference"]={"total":len(pairs),"outputs":len(lines),"marked_unknown_or_generation":marked,"exact_reference_matches":exact,"boundary_normalized_exact":trimmed,"notice":"Independent installed rule-based baseline, not embedded into Lexora; marker-free output is not proof of accuracy."}
    return stats

def main():
    p=argparse.ArgumentParser();p.add_argument("--out",type=Path,required=True);p.add_argument("--flores",type=Path,required=True)
    p.add_argument("--tatoeba-bn-en",type=Path);p.add_argument("--tatoeba-es-pt",type=Path);p.add_argument("--apertium",action="store_true")
    a=p.parse_args();a.out.mkdir(parents=True,exist_ok=True)
    fixtures=json.loads(Path(__file__).with_name("translation_cases.json").read_text())+json.loads(Path(__file__).with_name("translation_v2_cases.json").read_text())+json.loads(Path(__file__).with_name("translation_v3_cases.json").read_text())+json.loads(Path(__file__).with_name("translation_v4_cases.json").read_text())
    mechanics=[]
    for f in fixtures:
        r=v4(f["source"],f["target"],f["input"])
        ok=r["status"]==f["expected_status"] and ("expected" not in f or nfc(r.get("output",""))==nfc(f["expected"]))
        mechanics.append({"id":f["id"],"pass":ok,"result":r})
        if not ok:print("FAIL",f["id"],f["input"],r,flush=True)
    summary={"mechanics":{"total":len(fixtures),"passed":sum(r["pass"] for r in mechanics)},"human_output_quality":"UNKNOWN"}
    (a.out/"mechanics.json").write_text(json.dumps(mechanics,ensure_ascii=False,indent=2))
    texts={}
    with tarfile.open(a.flores,"r:gz") as tar:
        for code,tag in {"en":"eng_Latn","bn":"ben_Beng","es":"spa_Latn","pt":"por_Latn"}.items():
            m=next(m for m in tar.getmembers() if m.isfile() and Path(m.name).name==tag+".devtest")
            texts[code]=tar.extractfile(m).read().decode().splitlines()
    assert all(len(lines)==1012 for lines in texts.values())
    modes={}
    if a.apertium:
        installed=subprocess.run(["apertium","-l"],capture_output=True,text=True,check=True).stdout
        print("APERTIUM MODES",installed)
        for pair,options in {("es","pt"):("es-pt","spa-por"),("pt","es"):("pt-es","por-spa")}.items():
            modes[pair]=next((x for x in options if x in installed.split()),None)
    summary["flores_sha256"]=hashlib.sha256(a.flores.read_bytes()).hexdigest()
    summary["flores"]={}
    with (a.out/"human_review.csv").open("w",encoding="utf-8-sig",newline="") as file:
        writer=csv.writer(file);writer.writerow(["dataset","engine","source","target","row","source_text","reference","output","status","reason","reviewer","adequacy","naturalness"])
        for source,target in sorted(PAIRS):
            summary["flores"][source+"-"+target]=evaluate(source,target,list(zip(texts[source],texts[target])),writer,modes.get((source,target)))
        summary["short_tatoeba"]={}
        for archive,lang1,lang2 in [(a.tatoeba_bn_en,"bn","en"),(a.tatoeba_es_pt,"es","pt")]:
            if not archive:continue
            with zipfile.ZipFile(archive) as z:
                def load(code):
                    names=[n for n in z.namelist() if n.endswith("."+code)]
                    assert len(names)==1,names
                    return z.read(names[0]).decode().splitlines()
                left,right=load(lang1),load(lang2)
            assert len(left)==len(right)
            pairs=list(dict.fromkeys((l,r) for l,r in zip(left,right) if 1<=len(l.split())<=12 and 1<=len(r.split())<=12))
            random.Random(20261203).shuffle(pairs);pairs=pairs[:1000]
            assert len(pairs)>=100
            summary["short_tatoeba"][lang1+"-"+lang2]={"archive_sha256":hashlib.sha256(archive.read_bytes()).hexdigest(),"forward":evaluate(lang1,lang2,pairs,writer,modes.get((lang1,lang2)),dataset="short-tatoeba"),"reverse":evaluate(lang2,lang1,[(b,a) for a,b in pairs],writer,modes.get((lang2,lang1)),dataset="short-tatoeba")}
    (a.out/"report.json").write_text(json.dumps(summary,ensure_ascii=False,indent=2))
    print(json.dumps(summary,ensure_ascii=False))
    return 0 if all(r["pass"] for r in mechanics) else 1
if __name__=="__main__":raise SystemExit(main())
