"""Experiment: bypass integrated bilingual lookup, NOT structural validation.

Use documented apertium-transfer -b input with exactly one explicit target per
original lexical unit. The original evaluator still runs and preserves its
results. This separate candidate may abstain, crash or produce incorrect text.
No arbitrary disambiguation, tag repair, punctuation replacement, learned
tagger, reference fitting, network translation or upstream resource changes.
"""
import argparse,csv,json,collections,unittest
from pathlib import Path
from bengali_unambiguous_transfer import (invoke,fields,Abstain,ToolFailure,
                                          validate_transfer_stream)
from translation_metrics import exact_scores

def flat_units(stream):
    """Locate flat lexical units; retain all formatting bytes verbatim."""
    units=[];i=0
    while i<len(stream):
        ch=stream[i]
        if ch=="\\":
            if i+1>=len(stream):raise Abstain("invalid_escape")
            i+=2;continue
        if ch=="[":
            i+=1
            while i<len(stream) and stream[i]!="]":
                i+=2 if stream[i]=="\\" else 1
            if i>=len(stream):raise Abstain("invalid_blank")
            i+=1;continue
        if ch!="^":
            if ch.isalpha() or ch in "$<>/{}]":raise Abstain("invalid_flat_stream")
            i+=1;continue
        start=i;i+=1
        while i<len(stream) and stream[i]!="$":
            if stream[i]=="\\":i+=2;continue
            if stream[i] in "^{}[]":raise Abstain("invalid_flat_unit")
            i+=1
        if i>=len(stream):raise Abstain("invalid_flat_unit")
        units.append((start,i+1,fields(stream[start+1:i])))
        i+=1
    if not units:raise Abstain("no_units")
    return units

def verified_bilingual(source,stream):
    validate_transfer_stream(source)
    a=flat_units(source);b=flat_units(stream)
    if len(a)!=len(b):raise Abstain("bilingual_alignment")
    source_projection=[];target_projection=[];last=0
    for old,new in zip(a,b):
        start,end,parts=new
        if len(old[2])!=1 or not parts or parts[0]!=old[2][0]:
            raise Abstain("bilingual_alignment")
        if len(parts)<2 or any(not t or t.startswith(("*","@","#")) for t in parts[1:]):
            raise Abstain("missing_bilingual_target")
        # Strictly one reading in the actual stream, not an arbitrary first
        # alternative. Even identical repeated alternatives are not rewritten.
        if len(parts)!=2:raise Abstain("multiple_bilingual_targets")
        source_projection.extend((stream[last:start],"^"+parts[0]+"$"))
        target_projection.extend((stream[last:start],"^"+parts[1]+"$"))
        last=end
    source_projection.append(stream[last:]);target_projection.append(stream[last:])
    # Compare all lexical and formatting content to prevent losing punctuation
    # or silently accepting a partial source-to-target mapping.
    if "".join(source_projection)!=source:raise Abstain("bilingual_alignment")
    validate_transfer_stream("".join(target_projection))
    return stream

def candidate(trace,bil,root,upstream,observed):
    d=trace["direction"];src,tgt=d.split("-")
    def put(k,v):
        observed[k]=v;return v
    try:
        stream=verified_bilingual(trace["stages"]["pretransfer"],bil)
        for stage,tool in (("t1x","apertium-transfer"),("t2x","apertium-interchunk"),("t3x","apertium-postchunk")):
            cmd=[tool]+(["-b"] if stage=="t1x" else [])+[upstream/f"apertium-bn-en.{d}.{stage}",root/f"{d}.{stage}.bin"]
            stream=validate_transfer_stream(put(stage,invoke(cmd,stream)))
        generated=put("generation",invoke(["lt-proc","-g",root/f"{d}.autogen.bin"],stream))
        if any(c in generated for c in "*#@"):raise Abstain("transfer_or_generation_marker")
        out=put("reformat",invoke(["apertium-retxt"],generated)).strip()
        if not out or out.casefold()==trace["source"].strip().casefold():raise Abstain("empty_or_unchanged")
        if any(c in out for c in "\r\n\0*#@"):raise Abstain("unexpected_output_shape")
        if tgt=="bn" and not any("\u0980"<=c<="\u09ff" for c in out):raise Abstain("target_script_missing")
        if tgt=="en" and any("\u0980"<=c<="\u09ff" for c in out):raise Abstain("source_script_retained")
        return out,"unreviewed_candidate"
    except Abstain as e:return "",str(e)

class Contract(unittest.TestCase):
    def test_exact_alignment(self):
        s="^book<n>$ ^.<sent>$[][\n]"
        b="^book<n>/বই<n>$ ^.<sent>/.<sent>$[][\n]"
        self.assertEqual(verified_bilingual(s,b),b)
    def test_abstains_on_ambiguity(self):
        for b in ("^book<n>/বই<n>/পুস্তক<n>$", "^book<n>/@book<n>$","^book<n>$",
                  "^other<n>/বই<n>$","^book<n>/বই<n$","^book<n>/বই<n>$ ^.<sent>/.<sent>$"):
            with self.subTest(b=b),self.assertRaises(Abstain):
                verified_bilingual("^book<n>$",b)
    def test_no_format_loss(self):
        with self.assertRaises(Abstain):
            verified_bilingual("^book<n>$[]","^book<n>/বই<n>$")

def main():
    p=argparse.ArgumentParser()
    for k in ("traces","bilingual","outputs","fst","upstream","out"):
        p.add_argument("--"+k,type=Path,required=True)
    a=p.parse_args();a.out.mkdir(parents=True,exist_ok=True)
    result=unittest.TextTestRunner(verbosity=2).run(unittest.defaultTestLoader.loadTestsFromTestCase(Contract))
    if not result.wasSuccessful():return 1
    def key(r):return (r["dataset"],r["direction"],int(r["row"]))
    traces={key(r):r for r in map(json.loads,a.traces.open(encoding="utf-8"))}
    bil={key(r):r for r in map(json.loads,a.bilingual.open(encoding="utf-8"))}
    references={key(r):r for r in csv.DictReader(a.outputs.open(encoding="utf-8-sig",newline=""))}
    assert len(traces)==len(references)==4024 and traces.keys()==references.keys()
    counts=collections.defaultdict(collections.Counter);errors=[]
    with (a.out/"candidate-traces.jsonl").open("w",encoding="utf-8") as out,(a.out/"candidate-outputs.csv").open("w",encoding="utf-8-sig",newline="") as f:
        w=csv.writer(f);w.writerow(["dataset","direction","row","source","reference","output","status","reviewer","adequacy","grammar","meaning"])
        for k,r in traces.items():
            counter=counts[k[0]+"/"+k[1]];counter["total"]+=1;stages={}
            if k not in bil:
                output,status="","original_abstention:"+r["status"]
            else:
                counter["bilingual_diagnostic_available"]+=1
                try:
                    output,status=candidate(r,bil[k]["biltrans"],a.fst,a.upstream,stages)
                except ToolFailure as e:
                    output,status="","engine_error:"+e.detail["stage"]
                    errors.append({"dataset":k[0],"direction":k[1],"row":k[2],**e.detail})
            counter[status]+=1
            for stage in stages:counter["reached:"+stage]+=1
            literal,boundary=exact_scores(output,references[k]["reference"])
            counter["literal_exact"]+=literal;counter["boundary_exact"]+=boundary
            out.write(json.dumps({"dataset":k[0],"direction":k[1],"row":k[2],"status":status,"stages":stages},ensure_ascii=False)+"\n")
            w.writerow([*k,r["source"],references[k]["reference"],output,status,"","","",""])
    assert sum(c["total"] for c in counts.values())==4024
    report={"groups":counts,"engine_errors":errors,"human_review":"NOT RUN",
            "note":"Unreviewed candidates are not accepted translations. Original full evaluation retained; no assertion relaxed."}
    (a.out/"report.json").write_text(json.dumps(report,ensure_ascii=False,indent=2)+"\n")
    print("PRETRANSLATED_CANDIDATE",json.dumps(report,ensure_ascii=False),flush=True)
    return int(bool(errors))
if __name__=="__main__":raise SystemExit(main())
